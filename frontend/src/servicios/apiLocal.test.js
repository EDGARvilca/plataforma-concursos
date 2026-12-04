import { beforeEach, describe, expect, it } from 'vitest'
import { pedirLocal, restablecerDatos } from './apiLocal.js'

// La versión sin servidor (GitHub Pages) tiene que respetar las mismas reglas que el backend.
const pedir = (ruta, metodo = 'GET', cuerpo) => pedirLocal(ruta, { metodo, cuerpo })
const entrar = (correo, clave) => pedir('/autenticacion/iniciar', 'POST', { correo, clave })
const comoOrganizador = () => entrar('organizador@demo.pe', 'Org123*')

/** Arma un concurso con un criterio, dos proyectos iguales y un jurado; lo deja en evaluación. */
async function concursoListoParaEvaluar() {
  await comoOrganizador()
  const concurso = await pedir('/concursos', 'POST', { nombre: 'Prueba de empate', estado: 'OPEN', minimoJurados: 1 })
  await pedir(`/concursos/${concurso.id}/rubrica`, 'POST', { nombre: 'Calidad', puntajeMaximo: 20, peso: 100 })
  const a = await pedir('/proyectos', 'POST', { concursoId: concurso.id, titulo: 'Proyecto A', integrantes: ['Ana'] })
  const b = await pedir('/proyectos', 'POST', { concursoId: concurso.id, titulo: 'Proyecto B', integrantes: ['Beto'] })
  // jurado@demo.pe es el usuario 3
  await pedir(`/concursos/${concurso.id}/asignaciones`, 'PUT', { asignar: [`${a.id}:3`, `${b.id}:3`] })
  await pedir(`/concursos/${concurso.id}/estado`, 'PUT', { estado: 'EVALUATION' })
  return { concurso, a, b }
}

async function calificarComoJurado(nombreConcurso, nota) {
  await entrar('jurado@demo.pe', 'Jurado123*')
  const { asignaciones } = await pedir('/jurado/asignaciones')
  // Las asignaciones traen el nombre del concurso; mi concurso de prueba se llama distinto a los de ejemplo
  const mias = asignaciones.filter((x) => x.concurso === nombreConcurso)
  const criterio = (await pedir(`/jurado/evaluaciones/${mias[0].id}`)).criterios[0]
  for (const asignacion of mias) {
    await pedir(`/jurado/evaluaciones/${asignacion.id}/enviar`, 'POST', { puntajes: { [criterio.id]: nota }, observaciones: '' })
  }
  return mias
}

describe('reglas de la versión sin servidor', () => {
  beforeEach(() => restablecerDatos())

  it('muestra las cuentas de prueba solo porque es la demo', async () => {
    expect(await pedir('/autenticacion/configuracion')).toEqual({ cuentasDemo: true })
  })

  it('no deja saltar ni retroceder fases', async () => {
    await comoOrganizador()
    // El concurso 1 de ejemplo está en evaluación
    await expect(pedir('/concursos/1/estado', 'PUT', { estado: 'OPEN' })).rejects.toThrow('No se puede pasar')
    // El concurso 2 está abierto, con rúbrica, pero todavía sin proyectos: no se puede evaluar
    await expect(pedir('/concursos/2/estado', 'PUT', { estado: 'EVALUATION' })).rejects.toThrow('proyectos')
  })

  it('congela la rúbrica durante la evaluación', async () => {
    await comoOrganizador()
    const rubrica = await pedir('/concursos/1/rubrica')
    expect(rubrica.editable).toBe(false)
    await expect(pedir('/concursos/1/rubrica', 'POST', { nombre: 'Nuevo', puntajeMaximo: 10, peso: 5 })).rejects.toThrow('ya no se puede cambiar')
  })

  it('empata a quienes sacan exactamente lo mismo y registra todo en el historial', async () => {
    const { concurso } = await concursoListoParaEvaluar()
    await calificarComoJurado(concurso.nombre, 15)

    await comoOrganizador()
    const { ranking } = await pedir(`/resultados/${concurso.id}`)
    expect(ranking.map((f) => f.puesto)).toEqual([1, 1])
    expect(ranking.every((f) => f.empate)).toBe(true)

    const historial = await pedir(`/concursos/${concurso.id}/historial`)
    const acciones = historial.map((r) => r.accion)
    expect(acciones).toContain('Cambio de fase')
    expect(acciones).toContain('Evaluación enviada')
  })

  it('no deja reenviar una evaluación ni calificar fuera de la fase de evaluación', async () => {
    const { concurso } = await concursoListoParaEvaluar()
    const [asignacion] = await calificarComoJurado(concurso.nombre, 12)
    await expect(pedir(`/jurado/evaluaciones/${asignacion.id}/enviar`, 'POST', { puntajes: {}, observaciones: '' }))
      .rejects.toThrow('ya fue enviada')

    await comoOrganizador()
    await pedir(`/concursos/${concurso.id}/estado`, 'PUT', { estado: 'CLOSED' })
    await entrar('jurado@demo.pe', 'Jurado123*')
    await expect(pedir(`/jurado/evaluaciones/${asignacion.id}/borrador`, 'PUT', { puntajes: {}, observaciones: '' }))
      .rejects.toThrow('Solo se puede calificar')
  })

  it('no asigna un jurado de la misma institución del proyecto', async () => {
    await comoOrganizador()
    const concurso = await pedir('/concursos', 'POST', { nombre: 'Conflictos', estado: 'OPEN' })
    // jurado@demo.pe pertenece al Colegio Santa Rosa
    const proyecto = await pedir('/proyectos', 'POST', {
      concursoId: concurso.id, titulo: 'Del mismo colegio', integrantes: ['Ana'], institucionGrado: 'Colegio Santa Rosa – 5.º',
    })
    const resultado = await pedir(`/concursos/${concurso.id}/asignaciones`, 'PUT', { asignar: [`${proyecto.id}:3`] })
    expect(resultado.asignadas).toBe(0)
    expect(resultado.conflictos[0]).toContain('misma institución')
  })
})

describe('invitaciones del administrador en la versión sin servidor', () => {
  beforeEach(() => restablecerDatos())

  const tokenDe = (enlace) => new URL(enlace.replace('#/', '')).searchParams.get('token')

  it('el invitado crea su propia contraseña con el enlace y recién ahí puede entrar', async () => {
    await entrar('admin@demo.pe', 'Admin123*')
    const invitado = await pedir('/administracion/usuarios/invitar', 'POST', { nombre: 'Lucía Prado', correo: 'lucia@correo.pe', rol: 'JUDGE' })
    expect(invitado.invitacionPendiente).toBe(true)
    await expect(entrar('lucia@correo.pe', '')).rejects.toThrow()

    const token = tokenDe(invitado.enlaceDemo)
    expect((await pedir(`/autenticacion/activacion?token=${token}`)).rol).toBe('Jurado')
    await expect(pedir('/autenticacion/activar', 'POST', { token, clave: 'Lucia2026!', confirmacion: 'Lucia2026!' }))
      .rejects.toThrow('privacidad')
    await pedir('/autenticacion/activar', 'POST', { token, clave: 'Lucia2026!', confirmacion: 'Lucia2026!', aceptaPrivacidad: true })

    expect((await entrar('lucia@correo.pe', 'Lucia2026!')).rol).toBe('JUDGE')
    await expect(pedir(`/autenticacion/activacion?token=${token}`)).rejects.toThrow('ya fue usado')
  })

  it('importa un CSV invitando las filas buenas y explicando las malas', async () => {
    await entrar('admin@demo.pe', 'Admin123*')
    const csv = 'Nombre completo;Correo;Rol;Institución\nAna Torres;ana@x.pe;Jurado;colegio santa rosa\nBeto Díaz;beto@x.pe;Rey;\nCaro Paz;admin@demo.pe;Organizador;\nDani Ruiz;dani@x.pe;Participante;\n'
    const formulario = new FormData()
    formulario.append('archivo', new File([csv], 'lista.csv', { type: 'text/csv' }))

    const resultado = await pedirLocal('/administracion/usuarios/importar', { metodo: 'POST', formulario })

    expect(resultado.invitados).toBe(1)
    expect(resultado.errores.map((e) => e.fila)).toEqual([3, 4, 5])
    expect(resultado.errores[0].motivo).toContain('Rol no reconocido')
    expect(resultado.errores[1].motivo).toContain('Ya existe')
    expect(resultado.errores[2].motivo).toContain('desde su concurso')
  })
})

describe('participantes invitados por el organizador en la versión sin servidor', () => {
  beforeEach(() => restablecerDatos())

  it('importa un salón por CSV: los nuevos activan su cuenta y solo ven ese concurso', async () => {
    await comoOrganizador()
    const csv = 'Nombre completo;Correo\nLucía Mendoza;lucia@x.pe\nX;corto@x.pe\nParticipante Demo;participante@demo.pe\nJurado Uno;jurado@demo.pe\n'
    const formulario = new FormData()
    formulario.append('archivo', new File([csv], 'salon.csv', { type: 'text/csv' }))

    // El concurso 2 de ejemplo está con inscripciones abiertas
    const resultado = await pedirLocal('/concursos/2/invitacion/participantes/importar', { metodo: 'POST', formulario })

    expect(resultado.invitados).toBe(2) // Lucía (nueva) y el participante demo (ya tenía cuenta)
    expect(resultado.errores.map((e) => e.motivo)).toEqual([
      expect.stringContaining('nombre completo'), expect.stringContaining('no de un participante')])

    const { registrados } = await pedir('/concursos/2/invitacion')
    const lucia = registrados.find((r) => r.correo === 'lucia@x.pe')
    expect(lucia.invitacionPendiente).toBe(true)
    expect(lucia.invitacionId).toBeNull()

    const { enlaceDemo } = await pedir(`/concursos/2/invitacion/registrados/${lucia.id}/reenviar`, 'POST')
    const token = new URL(enlaceDemo.replace('#/', '')).searchParams.get('token')
    await pedir('/autenticacion/activar', 'POST', { token, clave: 'Lucia2026!', confirmacion: 'Lucia2026!', aceptaPrivacidad: true })
    await entrar('lucia@x.pe', 'Lucia2026!')
    const { convocatoriasAbiertas } = await pedir('/participante/inicio')
    expect(convocatoriasAbiertas.map((c) => c.id)).toEqual([2])
  })
})

describe('eliminar un concurso creado por error en la versión sin servidor', () => {
  beforeEach(() => restablecerDatos())

  it('borra un borrador vacío con todo lo suyo, pero solo si escribes bien su nombre', async () => {
    await comoOrganizador()
    const concurso = await pedir('/concursos', 'POST', { nombre: 'Concurso por error', estado: 'DRAFT' })
    await pedir(`/concursos/${concurso.id}/categorias`, 'POST', { nombre: 'General', descripcion: '', activa: true })
    await pedir(`/concursos/${concurso.id}/rubrica`, 'POST', { nombre: 'Calidad', puntajeMaximo: 20, peso: 100 })

    await expect(pedir(`/concursos/${concurso.id}`, 'DELETE', { confirmacion: 'Concurso' })).rejects.toThrow('escribe el nombre')
    await pedir(`/concursos/${concurso.id}`, 'DELETE', { confirmacion: '  concurso POR error ' })

    const concursos = await pedir('/concursos')
    expect(concursos.some((c) => c.id === concurso.id)).toBe(false)
    await entrar('admin@demo.pe', 'Admin123*')
    const historial = await pedir('/administracion/historial')
    expect(historial[0]).toMatchObject({ accion: 'Concurso eliminado', detalle: 'Concurso por error' })
  })

  it('no borra concursos que ya no son borrador ni borradores con proyectos', async () => {
    await comoOrganizador()
    // El concurso 2 de ejemplo está con inscripciones abiertas
    const abierto = await pedir('/concursos/2')
    await expect(pedir('/concursos/2', 'DELETE', { confirmacion: abierto.concurso.nombre })).rejects.toThrow('Solo se puede eliminar')

    const borrador = await pedir('/concursos', 'POST', { nombre: 'Con proyecto', estado: 'DRAFT' })
    await pedir('/proyectos', 'POST', { concursoId: borrador.id, titulo: 'Proyecto', integrantes: ['Ana'] })
    await expect(pedir(`/concursos/${borrador.id}`, 'DELETE', { confirmacion: 'Con proyecto' })).rejects.toThrow('proyectos registrados')
  })
})

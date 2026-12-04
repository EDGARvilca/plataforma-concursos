// API local.
// Cuando la página se publica sin backend (GitHub Pages), este archivo hace de "servidor":
// responde a las mismas rutas que la API real de Spring Boot, pero guarda los datos en el
// navegador de quien la usa (localStorage). Así los cambios sobreviven a recargar la página,
// aunque cada persona ve solo sus propios datos. Cuando exista la base de datos, bastará con
// apagar este modo y la página hablará con el servidor real.

import { ErrorApi } from './ErrorApi.js'

// ---------------------------------------------------------------------------
// Utilidades de fecha
// ---------------------------------------------------------------------------

function fechaDesdeHoy(dias) {
  const fecha = new Date()
  fecha.setDate(fecha.getDate() + dias)
  return fecha.toISOString().slice(0, 10)
}

function momentoDesdeHoy(dias) {
  const fecha = new Date()
  fecha.setDate(fecha.getDate() + dias)
  return fecha.toISOString()
}

// ---------------------------------------------------------------------------
// Datos de ejemplo (mismos que carga el backend la primera vez que arranca)
// ---------------------------------------------------------------------------

const ROLES = {
  ADMIN: 'Administrador',
  ORGANIZER: 'Organizador',
  JUDGE: 'Jurado',
  PARTICIPANT: 'Participante',
}

const ESTADOS_CONCURSO = {
  DRAFT: 'Borrador',
  OPEN: 'Inscripciones abiertas',
  EVALUATION: 'En evaluación',
  CLOSED: 'Cerrado',
}

const CLAVE_DATOS = 'evalua-concursos-datos-v1'

/** Datos de ejemplo con los que arranca la aplicación (los mismos que carga el backend la primera vez). */
const crearDatosIniciales = () => ({
  siguienteId: 100,
  instituciones: [
    { id: 1, nombre: 'Universidad Nacional de Educación', ciudad: 'Lima', activa: true },
    { id: 2, nombre: 'Colegio Santa Rosa', ciudad: 'Lima', activa: true },
    { id: 3, nombre: 'Instituto Tecnológico del Norte', ciudad: 'Trujillo', activa: true },
  ],
  usuarios: [
    { id: 1, nombre: 'Administrador Demo', correo: 'admin@demo.pe', clave: 'Admin123*', rol: 'ADMIN', institucionId: 1, activo: true },
    { id: 2, nombre: 'Coordinador Demo', correo: 'organizador@demo.pe', clave: 'Org123*', rol: 'ORGANIZER', institucionId: 1, activo: true },
    { id: 3, nombre: 'Jurado Uno', correo: 'jurado@demo.pe', clave: 'Jurado123*', rol: 'JUDGE', institucionId: 2, activo: true },
    { id: 4, nombre: 'Jurado Dos', correo: 'jurado2@demo.pe', clave: 'Jurado123*', rol: 'JUDGE', institucionId: 3, activo: true },
    { id: 5, nombre: 'Jurado Tres', correo: 'jurado3@demo.pe', clave: 'Jurado123*', rol: 'JUDGE', institucionId: null, activo: true },
    { id: 6, nombre: 'Participante Demo', correo: 'participante@demo.pe', clave: 'Part123*', rol: 'PARTICIPANT', institucionId: 2, activo: true },
  ],
  concursos: [
    {
      id: 1, nombre: 'Feria de Innovación 2026',
      descripcion: 'Evento demostrativo para gestionar proyectos, jurados, rúbricas, evaluaciones y resultados en un único flujo digital.',
      fechaInicio: fechaDesdeHoy(-20), fechaCierre: fechaDesdeHoy(30), estado: 'EVALUATION',
      tipo: 'Tecnología e innovación', cupoMaximo: 150, minimoJurados: 2,
      condiciones: 'Trabajos originales, en equipos de hasta 4 integrantes. Archivo en PDF de máximo 10 MB.',
      organizadorId: 2, nombreBases: 'bases-feria-innovacion-2026.pdf',
    },
    {
      id: 2, nombre: 'Olimpiada de Ciencias 2026',
      descripcion: 'Convocatoria abierta para estudiantes de secundaria con proyectos de ciencias naturales.',
      fechaInicio: fechaDesdeHoy(-3), fechaCierre: fechaDesdeHoy(45), estado: 'OPEN',
      tipo: 'Ciencias naturales', cupoMaximo: 80, minimoJurados: 2,
      condiciones: 'Equipos de hasta 3 estudiantes.',
      organizadorId: 2, nombreBases: null,
    },
  ],
  categorias: [
    { id: 1, concursoId: 1, nombre: 'Investigación', descripcion: 'Proyectos de indagación e investigación aplicada.', activa: true },
    { id: 2, concursoId: 1, nombre: 'Innovación tecnológica', descripcion: 'Soluciones, prototipos y productos tecnológicos.', activa: true },
    { id: 3, concursoId: 1, nombre: 'Emprendimiento', descripcion: 'Propuestas con potencial de impacto y sostenibilidad.', activa: true },
    { id: 4, concursoId: 2, nombre: 'Biología y ambiente', descripcion: 'Estudios sobre seres vivos y su entorno.', activa: true },
    { id: 5, concursoId: 2, nombre: 'Física y química', descripcion: 'Experimentos y modelos de ciencias exactas.', activa: true },
  ],
  criterios: [
    { id: 1, concursoId: 1, nombre: 'Problema y objetivos', descripcion: 'Claridad, pertinencia y coherencia del problema planteado.', puntajeMaximo: 20, peso: 25 },
    { id: 2, concursoId: 1, nombre: 'Metodología', descripcion: 'Rigor del procedimiento, evidencias y trazabilidad del trabajo.', puntajeMaximo: 20, peso: 25 },
    { id: 3, concursoId: 1, nombre: 'Innovación e impacto', descripcion: 'Originalidad, utilidad, viabilidad e impacto de la propuesta.', puntajeMaximo: 20, peso: 30 },
    { id: 4, concursoId: 1, nombre: 'Presentación', descripcion: 'Claridad de resultados, conclusiones y comunicación del proyecto.', puntajeMaximo: 20, peso: 20 },
    { id: 5, concursoId: 2, nombre: 'Método científico', descripcion: 'Hipótesis, experimento y conclusiones.', puntajeMaximo: 10, peso: 50 },
    { id: 6, concursoId: 2, nombre: 'Originalidad', descripcion: 'Aporte propio de las y los estudiantes.', puntajeMaximo: 10, peso: 30 },
    { id: 7, concursoId: 2, nombre: 'Exposición', descripcion: 'Claridad al explicar el trabajo.', puntajeMaximo: 10, peso: 20 },
  ],
  proyectos: [
    {
      id: 1, concursoId: 1, categoriaId: 1, titulo: 'Filtro ecológico de agua',
      resumen: 'Sistema de purificación con materiales de bajo costo y evaluación de parámetros básicos de calidad.',
      integrantes: 'Ana Pérez / Luis Torres', institucionGrado: '5.º de secundaria', participanteId: 6,
      observacion: '', nombreArchivo: 'informe-filtro-ecologico.pdf', fechaEnvio: momentoDesdeHoy(-12),
    },
    {
      id: 2, concursoId: 1, categoriaId: 2, titulo: 'Sensor de alerta vial',
      resumen: 'Prototipo de advertencia de proximidad vehicular orientado a prevención de accidentes.',
      integrantes: 'María Soto / Diego Ramos', institucionGrado: '4.º de secundaria', participanteId: null,
      observacion: 'Falta adjuntar el presupuesto del prototipo.', nombreArchivo: 'sensor-alerta-vial.pdf', fechaEnvio: momentoDesdeHoy(-10),
    },
    {
      id: 3, concursoId: 1, categoriaId: 3, titulo: 'BioMaceta circular',
      resumen: 'Maceta biodegradable elaborada con residuos orgánicos y propuesta de comercialización escolar.',
      integrantes: 'Camila Rojas / André León', institucionGrado: '5.º de secundaria', participanteId: null,
      observacion: '', nombreArchivo: 'biomaceta.pdf', fechaEnvio: momentoDesdeHoy(-9),
    },
    {
      id: 4, concursoId: 1, categoriaId: 2, titulo: 'Riego inteligente escolar',
      resumen: 'Sistema de riego automatizado con sensores de humedad para áreas verdes educativas.',
      integrantes: 'Lucía Flores / Mateo Ruiz', institucionGrado: '3.º de secundaria', participanteId: null,
      observacion: '', nombreArchivo: 'riego-inteligente.pdf', fechaEnvio: momentoDesdeHoy(-8),
    },
  ],
  asignaciones: [
    { id: 1, proyectoId: 1, juradoId: 3 },
    { id: 2, proyectoId: 1, juradoId: 4 },
    { id: 3, proyectoId: 2, juradoId: 3 },
    { id: 4, proyectoId: 2, juradoId: 5 },
    { id: 5, proyectoId: 3, juradoId: 4 },
    { id: 6, proyectoId: 3, juradoId: 5 },
    { id: 7, proyectoId: 4, juradoId: 3 },
    { id: 8, proyectoId: 4, juradoId: 4 },
  ],
  // Código de invitación de la convocatoria abierta, para probar el registro de participantes
  invitaciones: [
    { id: 1, concursoId: 2, codigo: 'OLIM-2026', venceEn: fechaDesdeHoy(45), maximoUsos: 80, dominio: null, requiereApoderado: false, activa: true, creadaEn: momentoDesdeHoy(-1) },
  ],
  // Quién entró a qué concurso con código (ver AccesoConcurso en el backend)
  accesos: [],
  // Historial de cambios (ver ServicioAuditoria en el backend)
  historial: [],
  // Enlaces para que los invitados por el administrador creen su contraseña
  activaciones: [],
  // clave: id de la asignación
  evaluaciones: {
    1: { puntajes: { 1: 18, 2: 17, 3: 19, 4: 18 }, observaciones: 'Muy buen manejo del problema; sustentar mejor los resultados.', enviada: true, fechaEnvio: momentoDesdeHoy(-4) },
    2: { puntajes: { 1: 17, 2: 18, 3: 18, 4: 19 }, observaciones: 'Prototipo sólido y bien documentado.', enviada: true, fechaEnvio: momentoDesdeHoy(-3) },
    3: { puntajes: { 1: 15, 2: 14, 3: 17, 4: 16 }, observaciones: 'Buena idea, falta validar con más pruebas.', enviada: true, fechaEnvio: momentoDesdeHoy(-2) },
    4: { puntajes: { 1: 14, 2: 15 }, observaciones: '', enviada: false, fechaEnvio: null },
  },
})

function cargarDatos() {
  try {
    const guardados = localStorage.getItem(CLAVE_DATOS)
    if (guardados) return JSON.parse(guardados)
  } catch {
    // si el navegador no deja leer, empiezo con los datos de ejemplo
  }
  return crearDatosIniciales()
}

function guardarDatos() {
  try {
    localStorage.setItem(CLAVE_DATOS, JSON.stringify(bd))
  } catch {
    // sin espacio o en ventana privada: los datos valen solo hasta recargar
  }
}

let bd = cargarDatos()
// Los datos guardados antes de que existieran las invitaciones no traen esa lista
if (!bd.invitaciones) bd.invitaciones = crearDatosIniciales().invitaciones
if (!bd.historial) bd.historial = []
if (!bd.activaciones) bd.activaciones = []
// Cada concurso al que entra alguien con código es un "acceso"; los datos viejos no lo tenían
if (!bd.accesos) {
  bd.accesos = bd.usuarios.filter((u) => u.invitacionId).map((u) => ({
    id: bd.siguienteId++, usuarioId: u.id, invitacionId: u.invitacionId,
    concursoId: bd.invitaciones.find((i) => i.id === u.invitacionId)?.concursoId, unidoEn: u.creadoEn ?? null,
    retirado: false, apoderado: null,
  }))
}

/** Vuelve a los datos de ejemplo y cierra la sesión. */
export function restablecerDatos() {
  bd = crearDatosIniciales()
  guardarDatos()
  usuarioActualId = null
  try {
    sessionStorage.removeItem('demo-usuario')
  } catch {
    // nada que limpiar
  }
}

let usuarioActualId = null
try {
  usuarioActualId = Number(sessionStorage.getItem('demo-usuario')) || null
} catch {
  usuarioActualId = null
}

// ---------------------------------------------------------------------------
// Funciones de apoyo (réplica de las reglas del backend)
// ---------------------------------------------------------------------------

const nuevoId = () => bd.siguienteId++
const concursoDe = (id) => bd.concursos.find((c) => c.id === Number(id))
const proyectoDe = (id) => bd.proyectos.find((p) => p.id === Number(id))
const usuarioDe = (id) => bd.usuarios.find((u) => u.id === Number(id))
const criteriosDe = (idConcurso) => bd.criterios.filter((c) => c.concursoId === idConcurso)
const categoriasDe = (idConcurso) => bd.categorias.filter((c) => c.concursoId === idConcurso)
const proyectosDe = (idConcurso) => bd.proyectos.filter((p) => p.concursoId === idConcurso).sort((a, b) => b.id - a.id)
const asignacionesDe = (idProyecto) => bd.asignaciones.filter((a) => a.proyectoId === idProyecto)
const codigoDe = (id) => `P-${String(id).padStart(3, '0')}`
const redondear = (valor, decimales = 1) => Math.round(valor * 10 ** decimales) / 10 ** decimales

function error(estado, mensaje) {
  return new ErrorApi(mensaje, estado)
}

function exigir(condicion, mensaje) {
  if (!condicion) throw error(400, mensaje)
}

function pesoRubrica(idConcurso) {
  return redondear(criteriosDe(idConcurso).reduce((suma, c) => suma + c.peso, 0))
}

function rubricaValida(idConcurso) {
  return Math.abs(pesoRubrica(idConcurso) - 100) < 0.01
}

/** Puntaje ponderado (0 a 100): Σ((puntaje / máximo) × peso) / Σ pesos × 100 */
function puntajePonderado(idConcurso, puntajes) {
  const criterios = criteriosDe(idConcurso)
  const pesoTotal = criterios.reduce((suma, c) => suma + c.peso, 0)
  if (pesoTotal <= 0) return 0
  const ponderado = criterios.reduce((suma, c) => suma + ((puntajes[c.id] ?? 0) / c.puntajeMaximo) * c.peso, 0)
  return redondear((ponderado / pesoTotal) * 100)
}

function estadoAsignacion(idAsignacion) {
  const evaluacion = bd.evaluaciones[idAsignacion]
  if (!evaluacion) return 'Pendiente'
  return evaluacion.enviada ? 'Enviada' : 'Borrador'
}

function estadoProyecto(proyecto) {
  const asignaciones = asignacionesDe(proyecto.id)
  const enviadas = asignaciones.filter((a) => bd.evaluaciones[a.id]?.enviada).length
  if (asignaciones.length === 0 || enviadas === 0) return 'Inscrito'
  return enviadas >= asignaciones.length ? 'Evaluado' : 'Evaluando'
}

function etapaDe(proyecto) {
  if (concursoDe(proyecto.concursoId).estado === 'CLOSED') return 3
  if (estadoProyecto(proyecto) !== 'Inscrito') return 2
  return asignacionesDe(proyecto.id).length === 0 ? 0 : 1
}

function progreso(idConcurso) {
  const proyectos = proyectosDe(idConcurso)
  const asignaciones = proyectos.flatMap((p) => asignacionesDe(p.id))
  const enviadas = asignaciones.filter((a) => bd.evaluaciones[a.id]?.enviada).length
  return {
    proyectos: proyectos.length,
    asignaciones: asignaciones.length,
    evaluacionesEnviadas: enviadas,
    avance: asignaciones.length === 0 ? 0 : redondear((enviadas * 100) / asignaciones.length),
    pesoRubrica: pesoRubrica(idConcurso),
  }
}

// ---------------------------------------------------------------------------
// Armado de las vistas JSON (mismos campos que devuelve Spring Boot)
// ---------------------------------------------------------------------------

function vistaUsuario(usuario) {
  const institucion = bd.instituciones.find((i) => i.id === usuario.institucionId)
  return {
    id: usuario.id, nombre: usuario.nombre, correo: usuario.correo, rol: usuario.rol, rolEtiqueta: ROLES[usuario.rol],
    activo: usuario.activo, institucionId: usuario.institucionId ?? null, institucion: institucion ? institucion.nombre : null,
    invitacionPendiente: Boolean(usuario.invitacionPendiente),
  }
}

function vistaConcurso(concurso) {
  const organizador = usuarioDe(concurso.organizadorId)
  return {
    id: concurso.id, nombre: concurso.nombre, descripcion: concurso.descripcion, fechaInicio: concurso.fechaInicio,
    fechaCierre: concurso.fechaCierre, estado: concurso.estado, estadoEtiqueta: ESTADOS_CONCURSO[concurso.estado],
    tipo: concurso.tipo, cupoMaximo: concurso.cupoMaximo, minimoJurados: concurso.minimoJurados ?? 2,
    condiciones: concurso.condiciones, organizadorId: organizador ? organizador.id : null,
    organizador: organizador ? organizador.nombre : null, tieneBases: Boolean(concurso.nombreBases), nombreBases: concurso.nombreBases,
  }
}

function vistaProyecto(proyecto) {
  const categoria = bd.categorias.find((c) => c.id === proyecto.categoriaId)
  return {
    id: proyecto.id, codigo: codigoDe(proyecto.id), titulo: proyecto.titulo, resumen: proyecto.resumen,
    integrantes: proyecto.integrantes, institucionGrado: proyecto.institucionGrado || null,
    categoriaId: categoria ? categoria.id : null, categoria: categoria ? categoria.nombre : 'Sin categoría',
    concursoId: proyecto.concursoId, concurso: concursoDe(proyecto.concursoId).nombre, estado: estadoProyecto(proyecto),
    observacion: proyecto.observacion || null, tieneArchivo: Boolean(proyecto.nombreArchivo),
    nombreArchivo: proyecto.nombreArchivo, fechaEnvio: proyecto.fechaEnvio, cantidadJurados: asignacionesDe(proyecto.id).length,
  }
}

const vistaCategoria = (c) => ({ id: c.id, nombre: c.nombre, descripcion: c.descripcion, activa: c.activa })
const vistaCriterio = (c) => ({ id: c.id, nombre: c.nombre, descripcion: c.descripcion, puntajeMaximo: c.puntajeMaximo, peso: c.peso })

function listaVerificacion(concurso) {
  const proyectos = proyectosDe(concurso.id)
  const minimo = concurso.minimoJurados ?? 2
  const todosCubiertos = proyectos.length > 0 && proyectos.every((p) => asignacionesDe(p.id).length >= minimo)
  return {
    categorias: categoriasDe(concurso.id).length, pesoRubrica: pesoRubrica(concurso.id), proyectos: proyectos.length,
    asignaciones: proyectos.reduce((suma, p) => suma + asignacionesDe(p.id).length, 0), minimoJurados: minimo,
    categoriasListas: categoriasDe(concurso.id).length > 0, rubricaLista: rubricaValida(concurso.id),
    juradosListos: todosCubiertos, proyectosListos: proyectos.length > 0,
  }
}

// ----- Historial (mismo que ServicioAuditoria del backend) -----
function anotar(usuario, concursoId, accion, detalle = null) {
  bd.historial.unshift({
    momento: new Date().toISOString(), usuario: usuario.nombre, correo: usuario.correo, concursoId, accion, detalle,
  })
  bd.historial = bd.historial.slice(0, 500)
}

// ----- Fases del concurso (mismas reglas que ReglasDeFase del backend) -----
const NOMBRE_FASE = ESTADOS_CONCURSO
const FASES_SIGUIENTES = { DRAFT: ['OPEN'], OPEN: ['DRAFT', 'EVALUATION'], EVALUATION: ['CLOSED'], CLOSED: [] }

function exigirCambioFase(actual, nueva, esAdmin) {
  exigir(nueva, 'Elige la nueva fase del concurso')
  if (actual === nueva) return
  const reabrir = actual === 'CLOSED' && nueva === 'EVALUATION'
  exigir(!reabrir || esAdmin, 'Un concurso cerrado solo lo puede reabrir un administrador')
  exigir(reabrir || FASES_SIGUIENTES[actual].includes(nueva),
    `No se puede pasar de «${NOMBRE_FASE[actual]}» a «${NOMBRE_FASE[nueva]}». El orden es: Borrador → Inscripciones abiertas → En evaluación → Cerrado.`)
}

const rubricaEditable = (concurso) => concurso.estado === 'DRAFT' || concurso.estado === 'OPEN'

/** Igual que CompetitionService.conflictOfInterest: misma institución del participante o escrita en el proyecto. */
function conflictoDeInteres(jurado, proyecto) {
  if (!jurado.institucionId) return null
  const participante = usuarioDe(proyecto.participanteId)
  if (participante?.institucionId === jurado.institucionId) return 'es de la misma institución que el participante'
  const simple = (texto) => String(texto ?? '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim()
  const institucion = bd.instituciones.find((i) => i.id === jurado.institucionId)
  if (institucion && proyecto.institucionGrado && simple(proyecto.institucionGrado).includes(simple(institucion.nombre))) {
    return 'el proyecto es de su misma institución'
  }
  return null
}

/**
 * Ranking con el mismo desempate del backend: puntaje, luego el criterio de mayor peso, luego el siguiente;
 * si siguen iguales, comparten puesto. Los proyectos sin evaluaciones van al final.
 */
function rankingDe(idConcurso) {
  const porPeso = [...criteriosDe(idConcurso)].sort((a, b) => b.peso - a.peso || a.id - b.id)
  const filas = proyectosDe(idConcurso).map((proyecto) => {
    const enviadas = asignacionesDe(proyecto.id).map((a) => bd.evaluaciones[a.id]).filter((e) => e?.enviada)
    const desempate = porPeso.map((c) => (enviadas.length === 0 ? 0
      : redondear(enviadas.reduce((suma, e) => suma + (e.puntajes[c.id] ?? 0) / c.puntajeMaximo, 0) / enviadas.length, 4)))
    return { ...filaRanking(proyecto), desempate }
  })
  const comparar = (a, b) => {
    const aEvaluado = a.evaluacionesEnviadas > 0
    if (aEvaluado !== b.evaluacionesEnviadas > 0) return aEvaluado ? -1 : 1
    if (b.promedio !== a.promedio) return b.promedio - a.promedio
    const distinto = a.desempate.findIndex((valor, i) => valor !== b.desempate[i])
    return distinto < 0 ? 0 : b.desempate[distinto] - a.desempate[distinto]
  }
  filas.sort(comparar)
  filas.forEach((fila, i) => {
    const igualAnterior = i > 0 && comparar(filas[i - 1], fila) === 0
    const igualSiguiente = i + 1 < filas.length && comparar(fila, filas[i + 1]) === 0
    fila.puesto = igualAnterior ? filas[i - 1].puesto : i + 1
    fila.empate = fila.evaluacionesEnviadas > 0 && (igualAnterior || igualSiguiente)
  })
  return filas.map(({ desempate, ...fila }) => fila)
}

function filaRanking(proyecto) {
  const asignaciones = asignacionesDe(proyecto.id)
  const puntajes = asignaciones
    .map((a) => bd.evaluaciones[a.id])
    .filter((e) => e?.enviada)
    .map((e) => puntajePonderado(proyecto.concursoId, e.puntajes))
  const promedio = puntajes.length === 0 ? 0 : redondear(puntajes.reduce((s, v) => s + v, 0) / puntajes.length, 2)
  let estado = 'Completo'
  if (asignaciones.length === 0) estado = 'Sin jurados'
  else if (puntajes.length === 0) estado = 'Pendiente'
  else if (puntajes.length < asignaciones.length) estado = 'Parcial'
  const categoria = bd.categorias.find((c) => c.id === proyecto.categoriaId)
  return {
    proyectoId: proyecto.id, titulo: proyecto.titulo, integrantes: proyecto.integrantes,
    categoria: categoria ? categoria.nombre : 'Sin categoría', evaluacionesEnviadas: puntajes.length,
    juradosAsignados: asignaciones.length, promedio, estado,
  }
}

function datosEvaluacion(asignacion) {
  const proyecto = proyectoDe(asignacion.proyectoId)
  const evaluacion = bd.evaluaciones[asignacion.id]
  const puntajes = evaluacion ? evaluacion.puntajes : {}
  return {
    asignacionId: asignacion.id, proyecto: vistaProyecto(proyecto), estado: estadoAsignacion(asignacion.id),
    criterios: criteriosDe(proyecto.concursoId).map(vistaCriterio), puntajes,
    observaciones: evaluacion ? evaluacion.observaciones : '', puntajeFinal: puntajePonderado(proyecto.concursoId, puntajes),
  }
}

// ---------------------------------------------------------------------------
// Reglas de acceso y de visibilidad
// ---------------------------------------------------------------------------

function usuarioActual() {
  const usuario = usuarioDe(usuarioActualId)
  if (!usuario) throw error(401, 'Sesión no iniciada')
  return usuario
}

/** El administrador ve todos los concursos; el organizador solo los suyos. */
function concursosVisibles(usuario) {
  return bd.concursos.filter((c) => usuario.rol === 'ADMIN' || c.organizadorId === usuario.id).sort((a, b) => b.id - a.id)
}

function concursoGestionable(id, usuario) {
  const concurso = concursoDe(id)
  if (!concurso) throw error(400, 'Concurso no encontrado')
  if (usuario.rol !== 'ADMIN' && concurso.organizadorId !== usuario.id) {
    throw error(400, 'No tienes permiso para administrar este concurso')
  }
  return concurso
}

function proyectoGestionable(id, usuario) {
  const proyecto = proyectoDe(id)
  if (!proyecto) throw error(400, 'Trabajo no encontrado')
  concursoGestionable(proyecto.concursoId, usuario)
  return proyecto
}

function asignacionDelJurado(id, usuario) {
  const asignacion = bd.asignaciones.find((a) => a.id === Number(id))
  if (!asignacion) throw error(400, 'Asignación no encontrada')
  if (asignacion.juradoId !== usuario.id) throw error(400, 'No tiene acceso a esta evaluación')
  return asignacion
}

function proyectoDelParticipante(id, usuario) {
  const proyecto = proyectoDe(id)
  if (!proyecto || proyecto.participanteId !== usuario.id) throw error(400, 'No tienes permiso para ver este proyecto')
  return proyecto
}

function convocatoriaAbierta(concurso) {
  return concurso.estado === 'OPEN' && (!concurso.fechaCierre || concurso.fechaCierre >= fechaDesdeHoy(0))
}

/** Mismo filtro que el backend: quien creó su cuenta con código solo ve los concursos a los que entró con código. */
function puedeVer(usuario, concurso) {
  if (!usuario.invitacionId && !usuario.soloSusConcursos) return true
  return bd.accesos.some((a) => a.usuarioId === usuario.id && a.concursoId === concurso.id && !a.retirado)
}

const convocatoriasDe = (usuario) => bd.concursos.filter((c) => convocatoriaAbierta(c) && puedeVer(usuario, c))

function unirIntegrantes(lista) {
  return (lista ?? []).map((n) => String(n).trim()).filter(Boolean).join(' / ')
}

function validarPuntajes(idConcurso, puntajes, completo) {
  for (const criterio of criteriosDe(idConcurso)) {
    const valor = puntajes[criterio.id]
    if (valor === undefined || valor === null) {
      exigir(!completo, 'Debe completar todos los criterios')
      continue
    }
    exigir(valor >= 0 && valor <= criterio.puntajeMaximo, `Puntaje fuera de rango en: ${criterio.nombre}`)
  }
}

function exigirEvaluacionAbierta(proyecto) {
  const concurso = concursoDe(proyecto.concursoId)
  exigir(concurso.estado === 'EVALUATION', `Solo se puede calificar mientras el concurso está «En evaluación» (ahora está «${NOMBRE_FASE[concurso.estado]}»)`)
}

function limpiarPuntajes(puntajes) {
  const limpios = {}
  Object.entries(puntajes ?? {}).forEach(([criterio, valor]) => {
    if (valor !== null && valor !== undefined && valor !== '') limpios[criterio] = Number(valor)
  })
  return limpios
}

// ---------------------------------------------------------------------------
// Tabla de rutas
// ---------------------------------------------------------------------------

const rutas = []

function ruta(metodo, patron, manejador, roles) {
  const expresion = new RegExp('^' + patron.replace(/:[a-z]+/gi, '([^/]+)') + '$')
  rutas.push({ metodo, expresion, manejador, roles })
}

const GESTION = ['ADMIN', 'ORGANIZER']

// ----- Autenticación -----
ruta('GET', '/autenticacion/yo', () => vistaUsuario(usuarioActual()))

ruta('POST', '/autenticacion/iniciar', ({ cuerpo }) => {
  const correo = String(cuerpo.correo ?? '').trim().toLowerCase()
  const usuario = bd.usuarios.find((u) => u.correo === correo && u.clave === cuerpo.clave)
  if (!usuario) throw error(401, 'El correo o la contraseña no son correctos')
  if (!usuario.activo) throw error(401, 'Tu cuenta está desactivada, comunícate con el administrador')
  usuarioActualId = usuario.id
  try {
    sessionStorage.setItem('demo-usuario', String(usuario.id))
  } catch {
    // sin sessionStorage la sesión dura solo mientras no se recargue la página
  }
  return vistaUsuario(usuario)
})

ruta('POST', '/autenticacion/salir', () => {
  usuarioActualId = null
  try {
    sessionStorage.removeItem('demo-usuario')
  } catch {
    // nada que limpiar
  }
  return { mensaje: 'Sesión cerrada' }
})

ruta('POST', '/autenticacion/olvide', () => ({
  mensaje: 'Esta versión no envía correos: la recuperación de contraseña funciona cuando la app está conectada al servidor.',
}))
ruta('GET', '/autenticacion/restablecer/validar', () => {
  throw error(400, 'El enlace de recuperación no es válido o ya venció')
})
ruta('POST', '/autenticacion/restablecer', () => {
  throw error(400, 'El enlace de recuperación no es válido o ya venció')
})

// ----- Registro de participantes con código de invitación -----
const ALFABETO_CODIGO = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'

function normalizarCodigo(codigo) {
  const limpio = String(codigo ?? '').toUpperCase().replace(/[^A-Z0-9]/g, '')
  return limpio.length === 8 ? `${limpio.slice(0, 4)}-${limpio.slice(4)}` : limpio
}

function codigoNuevo() {
  let codigo
  do {
    const azar = crypto.getRandomValues(new Uint32Array(8))
    const letras = Array.from(azar, (n) => ALFABETO_CODIGO[n % ALFABETO_CODIGO.length]).join('')
    codigo = `${letras.slice(0, 4)}-${letras.slice(4)}`
  } while (bd.invitaciones.some((i) => i.codigo === codigo))
  return codigo
}

/** Cupos ocupados: los accesos no retirados de ese código. */
const usosDe = (invitacion) => bd.accesos.filter((a) => a.invitacionId === invitacion.id && !a.retirado).length

/** Mismas reglas que InvitacionConcurso.motivoNoDisponible del backend. */
function motivoNoDisponible(invitacion) {
  const concurso = concursoDe(invitacion.concursoId)
  const hoy = fechaDesdeHoy(0)
  if (!invitacion.activa) return 'El código fue desactivado por el organizador'
  if (invitacion.venceEn && hoy > invitacion.venceEn) return 'El código ya venció'
  if (concurso.fechaCierre && hoy > concurso.fechaCierre) return 'Las inscripciones del concurso ya cerraron'
  if (invitacion.maximoUsos && usosDe(invitacion) >= invitacion.maximoUsos) return 'El código llegó al máximo de inscritos'
  if (concurso.estado === 'DRAFT') return 'El concurso todavía no abre inscripciones'
  if (concurso.estado !== 'OPEN') return 'El concurso ya no recibe inscripciones'
  return null
}

function invitacionDisponible(codigo) {
  const invitacion = bd.invitaciones.find((i) => i.codigo === normalizarCodigo(codigo))
  exigir(invitacion, 'El código no es válido. Revisa que esté bien escrito.')
  const motivo = motivoNoDisponible(invitacion)
  exigir(!motivo, motivo)
  return invitacion
}

/** Si el concurso es para menores, exige el nombre y la autorización del apoderado. */
function apoderadoDe(invitacion, cuerpo) {
  if (!invitacion.requiereApoderado) return null
  const nombre = String(cuerpo.apoderado ?? '').trim()
  exigir(nombre.length >= 3, 'Escribe el nombre completo de tu padre, madre o apoderado')
  exigir(cuerpo.autorizaApoderado === true, 'Este concurso necesita la autorización de tu padre, madre o apoderado')
  return nombre
}

function crearAcceso(usuario, invitacion, apoderado) {
  bd.accesos.push({
    id: nuevoId(), usuarioId: usuario.id, invitacionId: invitacion.id, concursoId: invitacion.concursoId,
    unidoEn: new Date().toISOString(), retirado: false, apoderado,
  })
}

ruta('GET', '/autenticacion/invitacion/:codigo', ({ p }) => {
  const invitacion = invitacionDisponible(decodeURIComponent(p[0]))
  const concurso = concursoDe(invitacion.concursoId)
  return {
    codigo: invitacion.codigo, concurso: concurso.nombre, descripcion: concurso.descripcion,
    fechaCierre: concurso.fechaCierre, dominio: invitacion.dominio, requiereApoderado: Boolean(invitacion.requiereApoderado),
  }
})

ruta('POST', '/autenticacion/unirse', ({ cuerpo }) => {
  const nombre = String(cuerpo.nombre ?? '').trim()
  const correo = String(cuerpo.correo ?? '').trim().toLowerCase()
  exigir(nombre.length >= 3, 'Escribe tu nombre completo')
  exigir(/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(correo), 'Escribe un correo válido')
  exigir(cuerpo.clave && cuerpo.clave.length >= 8, 'La contraseña requiere al menos 8 caracteres')
  exigir(cuerpo.clave === cuerpo.confirmacion, 'Las contraseñas no coinciden')
  exigir(cuerpo.aceptaPrivacidad === true, 'Para crear tu cuenta debes aceptar la política de privacidad')
  const invitacion = invitacionDisponible(cuerpo.codigo)
  const apoderado = apoderadoDe(invitacion, cuerpo)
  exigir(!invitacion.dominio || correo.endsWith('@' + invitacion.dominio), `Este concurso solo acepta correos @${invitacion.dominio}`)
  exigir(!bd.usuarios.some((u) => u.correo === correo), 'Ya tienes una cuenta con ese correo. Inicia sesión y, en «Mis proyectos», agrega el código de este concurso.')
  // Sin servidor no hay correos, así que la cuenta queda lista de una vez
  const ahora = new Date().toISOString()
  const usuario = {
    id: nuevoId(), nombre, correo, clave: cuerpo.clave, rol: 'PARTICIPANT', institucionId: null, activo: true,
    invitacionId: invitacion.id, creadoEn: ahora, aceptoPrivacidadEn: ahora,
  }
  bd.usuarios.push(usuario)
  crearAcceso(usuario, invitacion, apoderado)
  return { mensaje: 'Cuenta creada.', correo, sinCorreo: true, concursoId: invitacion.concursoId }
})

// En la demo sí hay cuentas de prueba y sus botones
ruta('GET', '/autenticacion/configuracion', () => ({ cuentasDemo: true }))

ruta('POST', '/autenticacion/confirmar-correo', () => {
  throw error(400, 'Esta versión no envía correos, así que no hay enlaces que confirmar')
})
ruta('POST', '/autenticacion/reenviar-confirmacion', () => ({
  mensaje: 'Esta versión no envía correos.',
}))

ruta('POST', '/participante/codigo', ({ cuerpo, usuario }) => {
  const invitacion = bd.invitaciones.find((i) => i.codigo === normalizarCodigo(cuerpo.codigo))
  exigir(invitacion, 'El código no es válido. Revisa que esté bien escrito.')
  const previo = bd.accesos.find((a) => a.usuarioId === usuario.id && a.concursoId === invitacion.concursoId)
  exigir(!previo, previo?.retirado ? 'El organizador retiró tu acceso a este concurso' : 'Ya estás inscrito en este concurso')
  invitacionDisponible(cuerpo.codigo)
  const apoderado = apoderadoDe(invitacion, cuerpo)
  exigir(!invitacion.dominio || usuario.correo.endsWith('@' + invitacion.dominio), `Este concurso solo acepta correos @${invitacion.dominio}`)
  crearAcceso(usuario, invitacion, apoderado)
  return vistaConcurso(concursoDe(invitacion.concursoId))
}, ['PARTICIPANT'])

// ----- Panel -----
ruta('GET', '/panel', ({ usuario }) => {
  const concursos = concursosVisibles(usuario)
  const proyectos = concursos.flatMap((c) => proyectosDe(c.id))
  const asignaciones = proyectos.flatMap((p) => asignacionesDe(p.id))
  const enviadas = asignaciones.filter((a) => bd.evaluaciones[a.id]?.enviada).length
  const activo = concursos.find((c) => c.estado === 'EVALUATION') || concursos.find((c) => c.estado === 'OPEN') || concursos[0] || null
  const esAdmin = usuario.rol === 'ADMIN'
  return {
    estadisticas: {
      concursos: concursos.length,
      concursosActivos: concursos.filter((c) => c.estado === 'OPEN' || c.estado === 'EVALUATION').length,
      proyectos: proyectos.length,
      jurados: bd.usuarios.filter((u) => u.rol === 'JUDGE').length,
      evaluacionesEnviadas: enviadas,
      asignaciones: asignaciones.length,
      avance: asignaciones.length === 0 ? 0 : redondear((enviadas * 100) / asignaciones.length),
    },
    concursoActivo: activo ? vistaConcurso(activo) : null,
    progreso: activo ? progreso(activo.id) : null,
    proyectosRecientes: [...proyectos].sort((a, b) => b.id - a.id).slice(0, 6).map(vistaProyecto),
    cantidadUsuarios: esAdmin ? bd.usuarios.length : null,
    cantidadInstituciones: esAdmin ? bd.instituciones.length : null,
    actividad: esAdmin
      ? [...bd.proyectos].sort((a, b) => String(b.fechaEnvio).localeCompare(String(a.fechaEnvio))).slice(0, 8).map((p) => ({
        texto: `Proyecto «${p.titulo}» recibido en ${concursoDe(p.concursoId).nombre}`, fecha: p.fechaEnvio,
      }))
      : [],
  }
}, GESTION)

// ----- Concursos -----
ruta('GET', '/concursos', ({ usuario }) => concursosVisibles(usuario).map(vistaConcurso), GESTION)

function datosConcurso(cuerpo) {
  exigir(cuerpo.nombre && String(cuerpo.nombre).trim(), 'El nombre es obligatorio')
  exigir(!cuerpo.fechaInicio || !cuerpo.fechaCierre || cuerpo.fechaCierre >= cuerpo.fechaInicio,
    'La fecha de cierre no puede ser anterior a la de inicio')
  exigir(cuerpo.cupoMaximo == null || cuerpo.cupoMaximo >= 1, 'El cupo máximo debe ser al menos 1')
  exigir(cuerpo.minimoJurados == null || cuerpo.minimoJurados >= 1, 'Se requiere al menos 1 jurado por proyecto')
  return {
    nombre: String(cuerpo.nombre).trim(), descripcion: cuerpo.descripcion || '', fechaInicio: cuerpo.fechaInicio,
    fechaCierre: cuerpo.fechaCierre, estado: cuerpo.estado || 'DRAFT', tipo: cuerpo.tipo || '',
    cupoMaximo: cuerpo.cupoMaximo, minimoJurados: cuerpo.minimoJurados, condiciones: cuerpo.condiciones || '',
  }
}

ruta('POST', '/concursos', ({ cuerpo, usuario }) => {
  exigir(!cuerpo.estado || ['DRAFT', 'OPEN'].includes(cuerpo.estado), 'Un concurso nuevo empieza en «Borrador» o «Inscripciones abiertas»')
  const concurso = { id: nuevoId(), ...datosConcurso(cuerpo), organizadorId: usuario.id, nombreBases: null }
  bd.concursos.push(concurso)
  anotar(usuario, concurso.id, 'Concurso creado', `${concurso.nombre} · ${NOMBRE_FASE[concurso.estado]}`)
  return vistaConcurso(concurso)
}, GESTION)

ruta('GET', '/concursos/:id', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  return {
    concurso: vistaConcurso(concurso), lista: listaVerificacion(concurso), progreso: progreso(concurso.id),
    organizadores: bd.usuarios.filter((u) => u.rol === 'ORGANIZER').map(vistaUsuario),
  }
}, GESTION)

ruta('PUT', '/concursos/:id', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  // La fase no se cambia desde aquí: solo con /estado, que revisa el orden y los requisitos
  const { estado, ...datos } = datosConcurso(cuerpo)
  Object.assign(concurso, datos)
  anotar(usuario, concurso.id, 'Datos del concurso editados', `Cierre: ${concurso.fechaCierre ?? '—'} · cupo: ${concurso.cupoMaximo ?? '—'}`)
  return vistaConcurso(concurso)
}, GESTION)

ruta('PUT', '/concursos/:id/estado', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const antes = concurso.estado
  exigirCambioFase(antes, cuerpo.estado, usuario.rol === 'ADMIN')
  if (cuerpo.estado === 'EVALUATION' && antes === 'OPEN') {
    exigir(rubricaValida(concurso.id), `La rúbrica debe sumar 100 % para iniciar la evaluación (suma actual: ${pesoRubrica(concurso.id)} %)`)
    const proyectos = proyectosDe(concurso.id)
    exigir(proyectos.length > 0, 'Todavía no hay proyectos inscritos para evaluar')
    const minimo = concurso.minimoJurados ?? 2
    const faltan = proyectos.filter((pr) => asignacionesDe(pr.id).length < minimo).length
    exigir(faltan === 0, `${faltan} proyecto(s) tienen menos de ${minimo} jurado(s). Completa las asignaciones antes de iniciar la evaluación.`)
  }
  concurso.estado = cuerpo.estado
  if (antes !== concurso.estado) anotar(usuario, concurso.id, 'Cambio de fase', `${NOMBRE_FASE[antes]} → ${NOMBRE_FASE[concurso.estado]}`)
  return vistaConcurso(concurso)
}, GESTION)

ruta('PUT', '/concursos/:id/organizador', ({ p, cuerpo, usuario }) => {
  exigir(usuario.rol === 'ADMIN', 'Solo un administrador puede cambiar el organizador')
  const organizador = usuarioDe(cuerpo.organizadorId)
  exigir(organizador && organizador.rol === 'ORGANIZER', 'Organizador no válido')
  const concurso = concursoDe(p[0])
  concurso.organizadorId = organizador.id
  return vistaConcurso(concurso)
}, GESTION)

ruta('POST', '/concursos/:id/bases', ({ p, formulario, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const archivo = formulario?.get('archivo')
  exigir(archivo && archivo.name, 'Selecciona el archivo de las bases')
  concurso.nombreBases = archivo.name
  return vistaConcurso(concurso)
}, GESTION)

// Igual que CompetitionService.delete: solo borradores sin inscritos ni proyectos, escribiendo el nombre
ruta('DELETE', '/concursos/:id', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  exigir(concurso.estado === 'DRAFT', `Solo se puede eliminar un concurso en «Borrador» (ahora está «${NOMBRE_FASE[concurso.estado]}»). Si ya no lo vas a usar, ciérralo.`)
  const escrito = String(cuerpo?.confirmacion ?? '').trim().toLowerCase()
  exigir(escrito === concurso.nombre.trim().toLowerCase(), 'Para confirmar, escribe el nombre del concurso tal como aparece')
  exigir(!bd.proyectos.some((pr) => pr.concursoId === concurso.id), 'El concurso ya tiene proyectos registrados: no se puede eliminar')
  exigir(!bd.accesos.some((a) => a.concursoId === concurso.id), 'El concurso ya tiene participantes inscritos (o retirados): no se puede eliminar')
  bd.invitaciones = bd.invitaciones.filter((i) => i.concursoId !== concurso.id)
  bd.criterios = bd.criterios.filter((c) => c.concursoId !== concurso.id)
  bd.categorias = bd.categorias.filter((c) => c.concursoId !== concurso.id)
  bd.concursos = bd.concursos.filter((c) => c.id !== concurso.id)
  anotar(usuario, concurso.id, 'Concurso eliminado', concurso.nombre)
  return null
}, GESTION)

// ----- Categorías -----
// ----- Código de invitación del concurso (organizador) -----
function datosInvitacion(concurso) {
  const activa = [...bd.invitaciones].reverse().find((i) => i.concursoId === concurso.id && i.activa)
  const motivo = activa ? motivoNoDisponible(activa) : null
  return {
    invitacion: activa ? {
      id: activa.id, codigo: activa.codigo, venceEn: activa.venceEn, maximoUsos: activa.maximoUsos, usos: usosDe(activa),
      dominio: activa.dominio, requiereApoderado: Boolean(activa.requiereApoderado), disponible: !motivo, motivo, creadaEn: activa.creadaEn,
    } : null,
    registrados: bd.accesos.filter((a) => a.concursoId === concurso.id).sort((a, b) => b.id - a.id).map((a) => {
      const u = usuarioDe(a.usuarioId)
      return {
        id: u.id, nombre: u.nombre, correo: u.correo, activo: u.activo, correoVerificado: true,
        invitacionPendiente: Boolean(u.invitacionPendiente), registradoEn: a.unidoEn,
        invitacionId: a.invitacionId, retirado: a.retirado,
        tieneProyecto: bd.proyectos.some((pr) => pr.participanteId === u.id && pr.concursoId === concurso.id), apoderado: a.apoderado,
      }
    }),
  }
}

/** Valida y limpia las condiciones del código (mismas reglas que el backend). */
function condicionesDe(cuerpo, ocupados) {
  exigir(!cuerpo.venceEn || cuerpo.venceEn >= fechaDesdeHoy(0), 'La fecha de vencimiento no puede ser anterior a hoy')
  const maximo = cuerpo.maximoUsos ?? null
  exigir(maximo === null || maximo >= 1, 'El máximo de inscritos debe ser al menos 1')
  exigir(maximo === null || maximo >= ocupados, `Ya hay ${ocupados} inscritos; el máximo no puede ser menor`)
  const dominio = String(cuerpo.dominio ?? '').trim().toLowerCase().replace(/^@/, '')
  exigir(!dominio || /^[a-z0-9-]+(\.[a-z0-9-]+)+$/.test(dominio), 'El dominio no es válido. Escríbelo así: une.edu.pe')
  return { venceEn: cuerpo.venceEn || null, maximoUsos: maximo, dominio: dominio || null, requiereApoderado: cuerpo.requiereApoderado === true }
}

ruta('GET', '/concursos/:id/historial', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  return bd.historial.filter((r) => r.concursoId === concurso.id).slice(0, 200)
}, GESTION)

ruta('GET', '/administracion/historial', () => bd.historial.slice(0, 200), ['ADMIN'])

ruta('GET', '/concursos/:id/invitacion', ({ p, usuario }) => datosInvitacion(concursoGestionable(p[0], usuario)), GESTION)

ruta('POST', '/concursos/:id/invitacion', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  exigir(['DRAFT', 'OPEN'].includes(concurso.estado), 'Las inscripciones de este concurso ya terminaron, no tiene sentido generar un código')
  const condiciones = condicionesDe(cuerpo, 0)
  bd.invitaciones.filter((i) => i.concursoId === concurso.id).forEach((i) => { i.activa = false })
  bd.invitaciones.push({
    id: nuevoId(), concursoId: concurso.id, codigo: codigoNuevo(), ...condiciones, activa: true, creadaEn: new Date().toISOString(),
  })
  anotar(usuario, concurso.id, 'Código de invitación generado', bd.invitaciones[bd.invitaciones.length - 1].codigo)
  return datosInvitacion(concurso)
}, GESTION)

ruta('PUT', '/concursos/:id/invitacion/condiciones', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const activa = [...bd.invitaciones].reverse().find((i) => i.concursoId === concurso.id && i.activa)
  exigir(activa, 'Este concurso no tiene un código activo')
  Object.assign(activa, condicionesDe(cuerpo, usosDe(activa)))
  anotar(usuario, concurso.id, 'Condiciones del código editadas', activa.codigo)
  return datosInvitacion(concurso)
}, GESTION)

ruta('PUT', '/concursos/:id/invitacion/desactivar', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  bd.invitaciones.filter((i) => i.concursoId === concurso.id).forEach((i) => { i.activa = false })
  anotar(usuario, concurso.id, 'Código de invitación desactivado')
  return datosInvitacion(concurso)
}, GESTION)

/** Igual que ServicioInvitaciones.invitarParticipante del backend. Devuelve el enlace de la demo si hace falta. */
function invitarParticipante(concurso, nombre, correo) {
  exigir(['DRAFT', 'OPEN'].includes(concurso.estado), 'Las inscripciones de este concurso ya terminaron')
  const correoLimpio = correoValido(correo)
  let persona = bd.usuarios.find((u) => u.correo === correoLimpio)
  if (!persona) {
    persona = crearPendiente({ nombre, correo: correoLimpio, rol: 'PARTICIPANT', soloSusConcursos: true })
  } else {
    exigir(persona.rol === 'PARTICIPANT', `Ese correo es de un ${ROLES[persona.rol].toLowerCase()}, no de un participante`)
    const previo = bd.accesos.find((a) => a.usuarioId === persona.id && a.concursoId === concurso.id)
    exigir(!previo, previo?.retirado ? 'Esa persona fue retirada de este concurso' : 'Ya está inscrito en este concurso')
    const codigo = [...bd.invitaciones].reverse().find((i) => i.concursoId === concurso.id && i.activa)
    exigir(!codigo?.requiereApoderado, 'Ya tiene cuenta: compártele el código del concurso para que dé la autorización de su apoderado')
  }
  bd.accesos.push({
    id: nuevoId(), usuarioId: persona.id, invitacionId: null, concursoId: concurso.id,
    unidoEn: new Date().toISOString(), retirado: false, apoderado: null,
  })
  return persona.invitacionPendiente ? enlaceDeActivacion(persona) : null
}

ruta('POST', '/concursos/:id/invitacion/participantes', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const enlace = invitarParticipante(concurso, cuerpo.nombre, cuerpo.correo)
  anotar(usuario, concurso.id, 'Participante invitado', cuerpo.correo)
  return { ...datosInvitacion(concurso), enlaceDemo: enlace }
}, GESTION)

ruta('POST', '/concursos/:id/invitacion/participantes/importar', async ({ p, formulario, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  exigir(['DRAFT', 'OPEN'].includes(concurso.estado), 'Las inscripciones de este concurso ya terminaron')
  const archivo = formulario.get('archivo')
  const resultado = await procesarCsv(archivo, (celdas) => invitarParticipante(concurso, celdas[0], celdas[1]))
  if (resultado.invitados > 0) anotar(usuario, concurso.id, 'Participantes importados', `${resultado.invitados} desde ${archivo.name}`)
  return resultado
}, GESTION)

ruta('POST', '/concursos/:id/invitacion/registrados/:uid/reenviar', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const persona = usuarioDe(p[1])
  exigir(persona && bd.accesos.some((a) => a.usuarioId === persona.id && a.concursoId === concurso.id), 'Esa persona no está inscrita en este concurso')
  exigir(persona.invitacionPendiente, 'Esa persona ya activó su cuenta')
  anotar(usuario, concurso.id, 'Invitación reenviada', persona.correo)
  return { ...datosInvitacion(concurso), enlaceDemo: enlaceDeActivacion(persona) }
}, GESTION)

ruta('PUT', '/concursos/:id/invitacion/registrados/:uid/retirar', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const acceso = bd.accesos.find((a) => a.usuarioId === Number(p[1]) && a.concursoId === concurso.id)
  exigir(acceso, 'Esa persona no entró con el código de este concurso')
  exigir(!acceso.retirado, 'Esa persona ya fue retirada del concurso')
  acceso.retirado = true
  const persona = usuarioDe(acceso.usuarioId)
  anotar(usuario, concurso.id, cuerpo.retirarProyecto ? 'Participante y proyecto retirados' : 'Participante retirado', `${persona.nombre} · ${persona.correo}`)
  if (cuerpo.retirarProyecto) {
    // Saco el proyecto junto con sus asignaciones y calificaciones
    const proyecto = bd.proyectos.find((pr) => pr.participanteId === acceso.usuarioId && pr.concursoId === concurso.id)
    if (proyecto) {
      bd.asignaciones.filter((a) => a.proyectoId === proyecto.id).forEach((a) => { delete bd.evaluaciones[a.id] })
      bd.asignaciones = bd.asignaciones.filter((a) => a.proyectoId !== proyecto.id)
      bd.proyectos = bd.proyectos.filter((pr) => pr.id !== proyecto.id)
    }
  }
  return datosInvitacion(concurso)
}, GESTION)

ruta('GET', '/concursos/:id/categorias', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  return categoriasDe(concurso.id).sort((a, b) => a.nombre.localeCompare(b.nombre)).map(vistaCategoria)
}, GESTION)

ruta('POST', '/concursos/:id/categorias', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  exigir(cuerpo.nombre && cuerpo.nombre.trim(), 'El nombre de la categoría es obligatorio')
  const categoria = { id: nuevoId(), concursoId: concurso.id, nombre: cuerpo.nombre.trim(), descripcion: cuerpo.descripcion || '', activa: Boolean(cuerpo.activa) }
  bd.categorias.push(categoria)
  return vistaCategoria(categoria)
}, GESTION)

ruta('PUT', '/concursos/:id/categorias/:cid', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const categoria = categoriasDe(concurso.id).find((c) => c.id === Number(p[1]))
  exigir(categoria, 'Categoría no encontrada')
  exigir(cuerpo.nombre && cuerpo.nombre.trim(), 'El nombre de la categoría es obligatorio')
  Object.assign(categoria, { nombre: cuerpo.nombre.trim(), descripcion: cuerpo.descripcion || '', activa: Boolean(cuerpo.activa) })
  return vistaCategoria(categoria)
}, GESTION)

// ----- Rúbrica -----
ruta('GET', '/concursos/:id/rubrica', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  return {
    criterios: criteriosDe(concurso.id).map(vistaCriterio), pesoTotal: pesoRubrica(concurso.id),
    valida: rubricaValida(concurso.id), editable: rubricaEditable(concurso),
  }
}, GESTION)

function validarCriterio(cuerpo) {
  exigir(cuerpo.nombre && cuerpo.nombre.trim(), 'El nombre del criterio es obligatorio')
  exigir(cuerpo.puntajeMaximo > 0 && cuerpo.peso > 0, 'Puntaje y peso deben ser mayores que cero')
}

ruta('POST', '/concursos/:id/rubrica', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  exigir(rubricaEditable(concurso), 'La rúbrica ya no se puede cambiar: cambiarla alteraría las notas ya puestas')
  validarCriterio(cuerpo)
  anotar(usuario, concurso.id, 'Criterio agregado', `${cuerpo.nombre} · peso ${cuerpo.peso} %`)
  const criterio = { id: nuevoId(), concursoId: concurso.id, nombre: cuerpo.nombre.trim(), descripcion: cuerpo.descripcion || '', puntajeMaximo: Number(cuerpo.puntajeMaximo), peso: Number(cuerpo.peso) }
  bd.criterios.push(criterio)
  return vistaCriterio(criterio)
}, GESTION)

ruta('PUT', '/concursos/:id/rubrica/:cid', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  exigir(rubricaEditable(concurso), 'La rúbrica ya no se puede cambiar: cambiarla alteraría las notas ya puestas')
  const criterio = criteriosDe(concurso.id).find((c) => c.id === Number(p[1]))
  exigir(criterio, 'Criterio no encontrado')
  anotar(usuario, concurso.id, 'Criterio editado', `${cuerpo.nombre} · peso ${cuerpo.peso} %`)
  validarCriterio(cuerpo)
  Object.assign(criterio, { nombre: cuerpo.nombre.trim(), descripcion: cuerpo.descripcion || '', puntajeMaximo: Number(cuerpo.puntajeMaximo), peso: Number(cuerpo.peso) })
  return vistaCriterio(criterio)
}, GESTION)

// ----- Asignación de jurados -----
ruta('GET', '/concursos/:id/asignaciones', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const proyectos = proyectosDe(concurso.id)
  return {
    concurso: vistaConcurso(concurso), proyectos: proyectos.map(vistaProyecto),
    jurados: bd.usuarios.filter((u) => u.rol === 'JUDGE' && u.activo).map(vistaUsuario),
    asignados: Object.fromEntries(proyectos.map((pr) => [pr.id, asignacionesDe(pr.id).map((a) => a.juradoId)])),
    minimoJurados: concurso.minimoJurados ?? 2,
  }
}, GESTION)

ruta('PUT', '/concursos/:id/asignaciones', ({ p, cuerpo, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  exigir(concurso.estado !== 'CLOSED', 'El concurso está cerrado: ya no se pueden cambiar los jurados')
  let asignadas = 0
  let quitadas = 0
  let bloqueadas = 0
  const conflictos = []
  const separar = (par) => par.split(':').map(Number)

  for (const par of cuerpo.asignar ?? []) {
    const [idProyecto, idJurado] = separar(par)
    const proyecto = proyectoDe(idProyecto)
    exigir(proyecto && proyecto.concursoId === concurso.id, 'El trabajo no pertenece a este concurso')
    const jurado = usuarioDe(idJurado)
    exigir(jurado && jurado.rol === 'JUDGE' && jurado.activo, 'Jurado no válido')
    const conflicto = conflictoDeInteres(jurado, proyecto)
    if (conflicto) {
      conflictos.push(`${jurado.nombre} → ${proyecto.titulo} (${conflicto})`)
    } else if (!asignacionesDe(idProyecto).some((a) => a.juradoId === idJurado)) {
      bd.asignaciones.push({ id: nuevoId(), proyectoId: idProyecto, juradoId: idJurado })
      asignadas += 1
    }
  }
  for (const par of cuerpo.quitar ?? []) {
    const [idProyecto, idJurado] = separar(par)
    const asignacion = asignacionesDe(idProyecto).find((a) => a.juradoId === idJurado)
    if (!asignacion) continue
    if (bd.evaluaciones[asignacion.id]) {
      bloqueadas += 1
    } else {
      bd.asignaciones.splice(bd.asignaciones.indexOf(asignacion), 1)
      quitadas += 1
    }
  }
  if (asignadas + quitadas > 0) anotar(usuario, concurso.id, 'Jurados asignados', `${asignadas} asignación(es) nuevas, ${quitadas} quitada(s)`)
  return { asignadas, quitadas, bloqueadas, conflictos }
}, GESTION)

// ----- Seguimiento de evaluaciones -----
ruta('GET', '/concursos/:id/evaluaciones', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  const filas = proyectosDe(concurso.id).flatMap((proyecto) => asignacionesDe(proyecto.id).map((asignacion) => {
    const evaluacion = bd.evaluaciones[asignacion.id]
    const categoria = bd.categorias.find((c) => c.id === proyecto.categoriaId)
    return {
      codigo: codigoDe(proyecto.id), proyecto: proyecto.titulo, categoria: categoria ? categoria.nombre : 'Sin categoría',
      jurado: usuarioDe(asignacion.juradoId).nombre, estado: estadoAsignacion(asignacion.id),
      puntaje: evaluacion?.enviada ? puntajePonderado(concurso.id, evaluacion.puntajes) : null,
      fechaEnvio: evaluacion?.enviada ? evaluacion.fechaEnvio : null,
    }
  }))
  return { concurso: vistaConcurso(concurso), filas, progreso: progreso(concurso.id) }
}, GESTION)

// ----- Proyectos (organizador) -----
ruta('GET', '/proyectos', ({ q, usuario }) => {
  const idConcurso = q.get('concursoId') ? Number(q.get('concursoId')) : null
  const concursos = concursosVisibles(usuario)
  const proyectos = concursos.filter((c) => !idConcurso || c.id === idConcurso).flatMap((c) => proyectosDe(c.id)).sort((a, b) => b.id - a.id)
  return { proyectos: proyectos.map(vistaProyecto), concursos: concursos.map(vistaConcurso) }
}, GESTION)

function datosProyecto(cuerpo, concurso) {
  const integrantes = unirIntegrantes(cuerpo.integrantes)
  exigir(cuerpo.titulo && cuerpo.titulo.trim() && integrantes, 'El título y los participantes son obligatorios')
  let categoriaId = null
  if (cuerpo.categoriaId) {
    const categoria = categoriasDe(concurso.id).find((c) => c.id === Number(cuerpo.categoriaId))
    exigir(categoria, 'Categoría no válida')
    categoriaId = categoria.id
  }
  return { titulo: cuerpo.titulo.trim(), resumen: cuerpo.resumen || '', integrantes, institucionGrado: cuerpo.institucionGrado || '', categoriaId }
}

ruta('POST', '/proyectos', ({ cuerpo, usuario }) => {
  const concurso = concursoGestionable(cuerpo.concursoId, usuario)
  const proyecto = {
    id: nuevoId(), concursoId: concurso.id, ...datosProyecto(cuerpo, concurso), participanteId: null,
    observacion: '', nombreArchivo: null, fechaEnvio: new Date().toISOString(),
  }
  bd.proyectos.push(proyecto)
  return vistaProyecto(proyecto)
}, GESTION)

ruta('GET', '/proyectos/:id', ({ p, usuario }) => {
  const proyecto = proyectoGestionable(p[0], usuario)
  return {
    proyecto: vistaProyecto(proyecto),
    jurados: asignacionesDe(proyecto.id).map((a) => ({ asignacionId: a.id, jurado: usuarioDe(a.juradoId).nombre, estado: estadoAsignacion(a.id) })),
    categorias: categoriasDe(proyecto.concursoId).filter((c) => c.activa).map(vistaCategoria),
  }
}, GESTION)

ruta('PUT', '/proyectos/:id', ({ p, cuerpo, usuario }) => {
  const proyecto = proyectoGestionable(p[0], usuario)
  Object.assign(proyecto, datosProyecto(cuerpo, concursoDe(proyecto.concursoId)))
  return vistaProyecto(proyecto)
}, GESTION)

ruta('PUT', '/proyectos/:id/observacion', ({ p, cuerpo, usuario }) => {
  const proyecto = proyectoGestionable(p[0], usuario)
  proyecto.observacion = (cuerpo.observacion ?? '').trim()
  return vistaProyecto(proyecto)
}, GESTION)

// ----- Resultados -----
ruta('GET', '/resultados/:id', ({ p, usuario }) => {
  const concurso = concursoGestionable(p[0], usuario)
  return {
    concurso: vistaConcurso(concurso), concursos: concursosVisibles(usuario).map(vistaConcurso),
    ranking: rankingDe(concurso.id), progreso: progreso(concurso.id),
  }
}, GESTION)

// ----- Jurado -----
ruta('GET', '/jurado/asignaciones', ({ usuario }) => {
  const lista = bd.asignaciones.filter((a) => a.juradoId === usuario.id).sort((a, b) => b.id - a.id).map((a) => {
    const proyecto = proyectoDe(a.proyectoId)
    const categoria = bd.categorias.find((c) => c.id === proyecto.categoriaId)
    return {
      id: a.id, codigo: codigoDe(proyecto.id), proyecto: proyecto.titulo, concurso: concursoDe(proyecto.concursoId).nombre,
      categoria: categoria ? categoria.nombre : 'Sin categoría', estado: estadoAsignacion(a.id),
    }
  })
  const enviadas = lista.filter((a) => a.estado === 'Enviada').length
  return {
    asignaciones: lista, total: lista.length, enviadas, pendientes: lista.length - enviadas,
    avance: lista.length === 0 ? 0 : Math.round((enviadas * 100) / lista.length),
  }
}, ['JUDGE'])

ruta('GET', '/jurado/asignaciones/:id', ({ p, usuario }) => {
  const asignacion = asignacionDelJurado(p[0], usuario)
  return { id: asignacion.id, proyecto: vistaProyecto(proyectoDe(asignacion.proyectoId)), estado: estadoAsignacion(asignacion.id) }
}, ['JUDGE'])

ruta('GET', '/jurado/evaluaciones/:id', ({ p, usuario }) => datosEvaluacion(asignacionDelJurado(p[0], usuario)), ['JUDGE'])

ruta('PUT', '/jurado/evaluaciones/:id/borrador', ({ p, cuerpo, usuario }) => {
  const asignacion = asignacionDelJurado(p[0], usuario)
  const proyecto = proyectoDe(asignacion.proyectoId)
  exigirEvaluacionAbierta(proyecto)
  exigir(!bd.evaluaciones[asignacion.id]?.enviada, 'La evaluación ya fue enviada y no puede volver a borrador')
  const puntajes = limpiarPuntajes(cuerpo.puntajes)
  validarPuntajes(proyecto.concursoId, puntajes, false)
  bd.evaluaciones[asignacion.id] = { puntajes, observaciones: (cuerpo.observaciones ?? '').trim(), enviada: false, fechaEnvio: null }
  return datosEvaluacion(asignacion)
}, ['JUDGE'])

ruta('POST', '/jurado/evaluaciones/:id/enviar', ({ p, cuerpo, usuario }) => {
  const asignacion = asignacionDelJurado(p[0], usuario)
  const proyecto = proyectoDe(asignacion.proyectoId)
  exigirEvaluacionAbierta(proyecto)
  exigir(!bd.evaluaciones[asignacion.id]?.enviada, 'Esta evaluación ya fue enviada y no se puede cambiar')
  const puntajes = limpiarPuntajes(cuerpo.puntajes)
  validarPuntajes(proyecto.concursoId, puntajes, true)
  anotar(usuario, proyecto.concursoId, 'Evaluación enviada', `${codigoDe(proyecto.id)} ${proyecto.titulo} · ${puntajePonderado(proyecto.concursoId, puntajes)} %`)
  bd.evaluaciones[asignacion.id] = {
    puntajes, observaciones: (cuerpo.observaciones ?? '').trim(), enviada: true, fechaEnvio: new Date().toISOString(),
  }
  return datosEvaluacion(asignacion)
}, ['JUDGE'])

// ----- Participante -----
ruta('GET', '/participante/inicio', ({ usuario }) => ({
  proyectos: bd.proyectos.filter((p) => p.participanteId === usuario.id).sort((a, b) => b.id - a.id)
    .map((p) => ({ proyecto: vistaProyecto(p), etapa: etapaDe(p) })),
  convocatoriasAbiertas: convocatoriasDe(usuario).map(vistaConcurso),
  etapas: ['Inscrito', 'Validado', 'Evaluación', 'Resultado'],
}), ['PARTICIPANT'])

ruta('GET', '/participante/registro', ({ q, usuario }) => {
  const abiertas = convocatoriasDe(usuario)
  const idPedido = q.get('concursoId') ? Number(q.get('concursoId')) : null
  const elegida = abiertas.find((c) => !idPedido || c.id === idPedido) || null
  const existente = elegida ? bd.proyectos.find((p) => p.participanteId === usuario.id && p.concursoId === elegida.id) : null
  return {
    convocatorias: abiertas.map(vistaConcurso), seleccionada: elegida ? vistaConcurso(elegida) : null,
    categorias: elegida ? categoriasDe(elegida.id).filter((c) => c.activa).map(vistaCategoria) : [],
    existente: existente ? vistaProyecto(existente) : null,
  }
}, ['PARTICIPANT'])

ruta('POST', '/participante/registro', ({ formulario, usuario }) => {
  const concurso = concursoDe(formulario.get('concursoId'))
  exigir(concurso && puedeVer(usuario, concurso), 'Convocatoria no encontrada')
  exigir(convocatoriaAbierta(concurso), 'Esta convocatoria no está recibiendo trabajos')
  const datos = datosProyecto({
    categoriaId: formulario.get('categoriaId'), titulo: formulario.get('titulo') ?? '', resumen: formulario.get('resumen') ?? '',
    integrantes: formulario.getAll('integrantes'), institucionGrado: formulario.get('institucionGrado') ?? '',
  }, concurso)
  let proyecto = bd.proyectos.find((p) => p.participanteId === usuario.id && p.concursoId === concurso.id)
  exigir(proyecto || !concurso.cupoMaximo || proyectosDe(concurso.id).length < concurso.cupoMaximo, 'Se alcanzó el cupo máximo de proyectos de esta convocatoria')
  const archivo = formulario.get('archivo')
  const hayArchivo = archivo && archivo.name
  exigir(hayArchivo || proyecto?.nombreArchivo, 'Selecciona el archivo de tu trabajo')
  if (!proyecto) {
    proyecto = { id: nuevoId(), concursoId: concurso.id, participanteId: usuario.id, observacion: '', nombreArchivo: null }
    bd.proyectos.push(proyecto)
  }
  Object.assign(proyecto, datos, { fechaEnvio: new Date().toISOString() })
  if (hayArchivo) proyecto.nombreArchivo = archivo.name
  return vistaProyecto(proyecto)
}, ['PARTICIPANT'])

ruta('GET', '/participante/proyectos/:id', ({ p, usuario }) => {
  const proyecto = proyectoDelParticipante(p[0], usuario)
  const comentarios = asignacionesDe(proyecto.id).map((a) => bd.evaluaciones[a.id])
    .filter((e) => e?.enviada && e.observaciones).map((e) => e.observaciones)
  return {
    proyecto: vistaProyecto(proyecto), etapa: etapaDe(proyecto), etapas: ['Inscrito', 'Validado', 'Evaluación', 'Resultado'],
    comentariosJurados: comentarios, puedeActualizar: concursoDe(proyecto.concursoId).estado === 'OPEN',
  }
}, ['PARTICIPANT'])

ruta('POST', '/participante/proyectos/:id/archivo', ({ p, formulario, usuario }) => {
  const proyecto = proyectoDelParticipante(p[0], usuario)
  exigir(concursoDe(proyecto.concursoId).estado === 'OPEN', 'La convocatoria ya no permite actualizar archivos')
  const archivo = formulario?.get('archivo')
  exigir(archivo && archivo.name, 'Selecciona el nuevo archivo')
  proyecto.nombreArchivo = archivo.name
  proyecto.fechaEnvio = new Date().toISOString()
  return vistaProyecto(proyecto)
}, ['PARTICIPANT'])

ruta('GET', '/participante/observaciones', ({ usuario }) => bd.proyectos.filter((p) => p.participanteId === usuario.id).map((p) => ({
  proyecto: vistaProyecto(p),
  comentariosJurados: asignacionesDe(p.id).map((a) => bd.evaluaciones[a.id]).filter((e) => e?.enviada && e.observaciones).map((e) => e.observaciones),
})), ['PARTICIPANT'])

ruta('GET', '/participante/resultados', ({ usuario }) => {
  // Un bloque por cada concurso en el que participo. El ranking se publica recién cuando el concurso se cierra.
  const mios = bd.proyectos.filter((p) => p.participanteId === usuario.id)
  const idsConcursos = [...new Set(mios.map((p) => p.concursoId))]
  return idsConcursos.map((id) => {
    const concurso = concursoDe(id)
    const publicado = concurso.estado === 'CLOSED'
    const ranking = publicado
      ? rankingDe(id)
      : []
    return {
      concurso: vistaConcurso(concurso), publicado, ranking,
      misProyectos: mios.filter((p) => p.concursoId === id).map((p) => p.id),
    }
  })
}, ['PARTICIPANT'])

// ----- Administración -----
ruta('GET', '/administracion/usuarios', () => [...bd.usuarios].sort((a, b) => a.nombre.localeCompare(b.nombre)).map(vistaUsuario), ['ADMIN'])

function validarUsuario(cuerpo, idActual) {
  exigir(cuerpo.nombre && cuerpo.nombre.trim() && cuerpo.correo && cuerpo.correo.trim() && cuerpo.rol, 'Nombre, correo y rol son obligatorios')
  const correo = cuerpo.correo.trim().toLowerCase()
  exigir(!bd.usuarios.some((u) => u.correo === correo && u.id !== idActual), 'El correo ya está registrado')
  exigir(!cuerpo.clave || cuerpo.clave.length >= 8, 'La contraseña requiere al menos 8 caracteres')
  return correo
}

ruta('POST', '/administracion/usuarios', ({ cuerpo, usuario: quienCrea }) => {
  const correo = validarUsuario(cuerpo)
  exigir(cuerpo.clave && cuerpo.clave.length >= 8, 'Completa los datos; la contraseña requiere al menos 8 caracteres')
  const usuario = {
    id: nuevoId(), nombre: cuerpo.nombre.trim(), correo, clave: cuerpo.clave, rol: cuerpo.rol,
    institucionId: cuerpo.institucionId ?? null, activo: cuerpo.activo !== false,
  }
  bd.usuarios.push(usuario)
  anotar(quienCrea, null, 'Usuario creado', `${usuario.correo} · ${ROLES[usuario.rol]}`)
  return vistaUsuario(usuario)
}, ['ADMIN'])

ruta('PUT', '/administracion/usuarios/:id', ({ p, cuerpo, usuario: quienEdita }) => {
  const usuario = usuarioDe(p[0])
  exigir(usuario, 'Usuario no encontrado')
  const correo = validarUsuario(cuerpo, usuario.id)
  const esMiCuenta = usuario.id === quienEdita.id
  exigir(!esMiCuenta || (usuario.correo === correo && usuario.rol === cuerpo.rol), 'Por seguridad, no puedes cambiar el correo ni el rol de tu sesión actual')
  exigir(!esMiCuenta || cuerpo.activo !== false, 'No puedes desactivar tu propia cuenta')
  const administradores = bd.usuarios.filter((u) => u.rol === 'ADMIN').length
  exigir(!(usuario.rol === 'ADMIN' && (cuerpo.rol !== 'ADMIN' || cuerpo.activo === false) && administradores <= 1), 'Debe existir al menos un administrador activo')
  Object.assign(usuario, { nombre: cuerpo.nombre.trim(), correo, rol: cuerpo.rol, institucionId: cuerpo.institucionId ?? null, activo: cuerpo.activo !== false })
  if (cuerpo.clave) usuario.clave = cuerpo.clave
  anotar(quienEdita, null, 'Usuario editado', `${usuario.correo} · ${ROLES[usuario.rol]}${usuario.activo ? '' : ' · desactivado'}${cuerpo.clave ? ' · contraseña cambiada' : ''}`)
  return vistaUsuario(usuario)
}, ['ADMIN'])

// ----- Invitaciones del administrador (ver ServicioInvitacionUsuarios en el backend) -----
const ROL_POR_TEXTO = {
  jurado: 'JUDGE', judge: 'JUDGE', organizador: 'ORGANIZER', organizer: 'ORGANIZER',
  administrador: 'ADMIN', admin: 'ADMIN',
}
const simplificarTexto = (texto) => String(texto ?? '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim().replace(/\s+/g, ' ')

/** Crea el enlace de activación. Sin servidor no hay correo, así que devuelvo el enlace para mostrarlo. */
function enlaceDeActivacion(usuario) {
  bd.activaciones.filter((a) => a.usuarioId === usuario.id).forEach((a) => { a.usado = true })
  const token = Array.from(crypto.getRandomValues(new Uint8Array(24)), (b) => b.toString(16).padStart(2, '0')).join('')
  bd.activaciones.push({ token, usuarioId: usuario.id, venceEn: Date.now() + 7 * 24 * 3600 * 1000, usado: false })
  const { origin, pathname } = window.location
  return `${origin}${pathname}#/activar-cuenta?token=${token}`
}

const PARTICIPANTES_DESDE_EL_CONCURSO = 'Los participantes se invitan desde su concurso (Configuración del concurso → Invitación de participantes), así quedan inscritos en él'
const nombreValido = (nombre) => {
  const limpio = String(nombre ?? '').trim().replace(/\s+/g, ' ')
  exigir(limpio.length >= 3, 'Escribe el nombre completo')
  return limpio
}
const correoValido = (correo) => {
  const limpio = String(correo ?? '').trim().toLowerCase()
  exigir(/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(limpio), 'Escribe un correo válido')
  return limpio
}

/** Igual que ServicioCuentasInvitadas.crearPendiente: cuenta sin contraseña hasta que la persona la active. */
function crearPendiente({ nombre, correo, rol, institucionId = null, soloSusConcursos = false }) {
  const nombreLimpio = nombreValido(nombre)
  const correoLimpio = correoValido(correo)
  exigir(ROLES[rol], 'Elige el rol')
  exigir(!bd.usuarios.some((u) => u.correo === correoLimpio), 'Ya existe una cuenta con ese correo')
  const usuario = {
    id: nuevoId(), nombre: nombreLimpio, correo: correoLimpio, clave: null, rol, institucionId,
    activo: true, invitacionPendiente: true, soloSusConcursos, creadoEn: new Date().toISOString(),
  }
  bd.usuarios.push(usuario)
  return usuario
}

function invitarPersonal(datos) {
  exigir(datos.rol !== 'PARTICIPANT', PARTICIPANTES_DESDE_EL_CONCURSO)
  return crearPendiente(datos)
}

/** Lee un CSV (con ; o ,) y procesa cada fila; las que fallan se devuelven con su número y motivo. */
async function procesarCsv(archivo, porFila) {
  exigir(archivo && archivo.name, 'Selecciona el archivo con la lista')
  // Leer Excel en el navegador necesitaría una librería pesada: en la demo solo acepto CSV
  exigir(archivo.name.toLowerCase().endsWith('.csv'), 'En esta versión de prueba sube la lista en CSV (en Excel: Guardar como → CSV). Con servidor también se acepta .xlsx.')
  const lineas = (await archivo.text()).replace(/^\uFEFF/, '').split(/\r?\n/).slice(1)
  exigir(lineas.length <= 500, `El archivo tiene ${lineas.length} filas; el máximo es 500 por vez`)
  let invitados = 0
  const errores = []
  lineas.forEach((linea, i) => {
    const celdas = linea.split(linea.includes(';') ? ';' : ',').map((c) => c.trim().replace(/^"|"$/g, ''))
    if (celdas.join('') === '') return
    try {
      porFila(celdas)
      invitados += 1
    } catch (fallo) {
      errores.push({ fila: i + 2, correo: celdas[1] ?? '', motivo: fallo.message })
    }
  })
  return { invitados, errores }
}

ruta('POST', '/administracion/usuarios/invitar', ({ cuerpo, usuario: admin }) => {
  const invitado = invitarPersonal(cuerpo)
  anotar(admin, null, 'Usuario invitado', `${invitado.correo} · ${ROLES[invitado.rol]}`)
  return { ...vistaUsuario(invitado), enlaceDemo: enlaceDeActivacion(invitado) }
}, ['ADMIN'])

ruta('POST', '/administracion/usuarios/:id/reenviar-invitacion', ({ p, usuario: admin }) => {
  const invitado = usuarioDe(p[0])
  exigir(invitado, 'Usuario no encontrado')
  exigir(invitado.invitacionPendiente, 'Esa persona ya activó su cuenta')
  anotar(admin, null, 'Invitación reenviada', invitado.correo)
  return { ...vistaUsuario(invitado), enlaceDemo: enlaceDeActivacion(invitado) }
}, ['ADMIN'])

ruta('POST', '/administracion/usuarios/importar', async ({ formulario, usuario: admin }) => {
  const archivo = formulario.get('archivo')
  const resultado = await procesarCsv(archivo, (celdas) => {
    exigir(!simplificarTexto(celdas[2]).startsWith('participante'), PARTICIPANTES_DESDE_EL_CONCURSO)
    const rol = ROL_POR_TEXTO[simplificarTexto(celdas[2])]
    exigir(rol, `Rol no reconocido: «${celdas[2] ?? ''}». Usa Jurado, Organizador o Administrador`)
    let institucionId = null
    if (celdas[3]) {
      const institucion = bd.instituciones.find((x) => simplificarTexto(x.nombre) === simplificarTexto(celdas[3]))
      exigir(institucion, `La institución «${celdas[3]}» no está registrada`)
      institucionId = institucion.id
    }
    invitarPersonal({ nombre: celdas[0], correo: celdas[1], rol, institucionId })
  })
  if (resultado.invitados > 0) anotar(admin, null, 'Usuarios importados', `${resultado.invitados} invitado(s) desde ${archivo.name}`)
  return resultado
}, ['ADMIN'])

function activacionVigente(token) {
  const activacion = bd.activaciones.find((a) => a.token === token)
  exigir(activacion, 'El enlace no es válido o ya fue usado')
  exigir(!activacion.usado && activacion.venceEn > Date.now(), 'El enlace ya venció o ya fue usado. Pide al administrador que te reenvíe la invitación.')
  return activacion
}

/** Concursos de la persona que piden autorización del apoderado y todavía no la tienen. */
function sinAutorizacionDeApoderado(usuario) {
  return bd.accesos.filter((a) => a.usuarioId === usuario.id && !a.retirado && !a.apoderado).filter((a) =>
    [...bd.invitaciones].reverse().find((i) => i.concursoId === a.concursoId && i.activa)?.requiereApoderado)
}

ruta('GET', '/autenticacion/activacion', ({ q }) => {
  const usuario = usuarioDe(activacionVigente(q.get('token')).usuarioId)
  return { nombre: usuario.nombre, correo: usuario.correo, rol: ROLES[usuario.rol], requiereApoderado: sinAutorizacionDeApoderado(usuario).length > 0 }
})

ruta('POST', '/autenticacion/activar', ({ cuerpo }) => {
  const activacion = activacionVigente(cuerpo.token)
  exigir(cuerpo.clave && cuerpo.clave.length >= 8, 'La contraseña requiere al menos 8 caracteres')
  exigir(cuerpo.clave === cuerpo.confirmacion, 'Las contraseñas no coinciden')
  exigir(cuerpo.aceptaPrivacidad === true, 'Para activar tu cuenta debes aceptar la política de privacidad')
  const usuario = usuarioDe(activacion.usuarioId)
  const faltaApoderado = sinAutorizacionDeApoderado(usuario)
  if (faltaApoderado.length > 0) {
    const apoderado = String(cuerpo.apoderado ?? '').trim()
    exigir(apoderado.length >= 3, 'Escribe el nombre completo de tu padre, madre o apoderado')
    exigir(cuerpo.autorizaApoderado === true, 'Este concurso necesita la autorización de tu padre, madre o apoderado')
    faltaApoderado.forEach((a) => { a.apoderado = apoderado })
  }
  Object.assign(usuario, { clave: cuerpo.clave, invitacionPendiente: false, aceptoPrivacidadEn: new Date().toISOString() })
  activacion.usado = true
  return { mensaje: 'Listo, tu cuenta está activa. Ya puedes iniciar sesión.', correo: usuario.correo }
})

ruta('GET', '/administracion/instituciones', () => [...bd.instituciones].sort((a, b) => a.nombre.localeCompare(b.nombre)), ['ADMIN'])

function validarInstitucion(cuerpo, idActual) {
  exigir(cuerpo.nombre && cuerpo.nombre.trim(), 'El nombre de la institución es obligatorio')
  exigir(!bd.instituciones.some((i) => i.nombre.toLowerCase() === cuerpo.nombre.trim().toLowerCase() && i.id !== idActual), 'Ya existe una institución con ese nombre')
}

ruta('POST', '/administracion/instituciones', ({ cuerpo }) => {
  validarInstitucion(cuerpo)
  const institucion = { id: nuevoId(), nombre: cuerpo.nombre.trim(), ciudad: cuerpo.ciudad || null, activa: Boolean(cuerpo.activa) }
  bd.instituciones.push(institucion)
  return institucion
}, ['ADMIN'])

ruta('PUT', '/administracion/instituciones/:id', ({ p, cuerpo }) => {
  const institucion = bd.instituciones.find((i) => i.id === Number(p[0]))
  exigir(institucion, 'Institución no encontrada')
  validarInstitucion(cuerpo, institucion.id)
  Object.assign(institucion, { nombre: cuerpo.nombre.trim(), ciudad: cuerpo.ciudad || null, activa: Boolean(cuerpo.activa) })
  return institucion
}, ['ADMIN'])

// ---------------------------------------------------------------------------
// Punto de entrada: lo usa servicios/api.js cuando la página está en modo local (sin backend)
// ---------------------------------------------------------------------------

/** Responde a una llamada como lo haría el servidor. `ruta` viene con su query, por ejemplo "/proyectos?concursoId=1". */
export async function pedirLocal(rutaCompleta, { metodo = 'GET', cuerpo, formulario } = {}) {
  // Una pequeña espera para que se sienta como una llamada real
  await new Promise((resolver) => setTimeout(resolver, 120))

  const [camino, consulta = ''] = rutaCompleta.split('?')
  const coincidencia = rutas
    .map((r) => ({ r, partes: r.expresion.exec(camino) }))
    .find(({ r, partes }) => partes && r.metodo === metodo)
  if (!coincidencia) throw error(404, 'Esta acción no existe en la versión sin servidor')

  const { r, partes } = coincidencia
  const esAcceso = camino.startsWith('/autenticacion')
  const usuario = esAcceso ? null : usuarioActual()
  if (r.roles && !r.roles.includes(usuario.rol)) throw error(403, 'No tienes permiso para esta sección')

  // Algunas rutas leen archivos (importar CSV), por eso espero la respuesta
  const respuesta = await r.manejador({
    p: partes.slice(1), q: new URLSearchParams(consulta), cuerpo: cuerpo ?? {}, formulario, usuario,
  })
  if (metodo !== 'GET') guardarDatos()
  // Devuelvo una copia para que la pantalla no pueda modificar los datos "del servidor" por accidente
  return JSON.parse(JSON.stringify(respuesta))
}

/** Archivos descargables de la versión sin servidor: un texto de ejemplo con el nombre que corresponde. */
export function archivoLocal(rutaCompleta, nombreSugerido) {
  let contenido = 'Archivo de ejemplo.\n'
  let nombre = nombreSugerido
  if (/^\/concursos\/\d+\/invitacion\/participantes\/plantilla$/.test(rutaCompleta)) {
    contenido = 'Nombre completo;Correo\nLucía Mendoza Ríos;lucia.mendoza@correo.pe\nDiego Paredes Soto;diego.paredes@correo.pe\n'
    nombre = 'plantilla-participantes.csv'
  }
  if (rutaCompleta === '/administracion/usuarios/plantilla') {
    // Sin servidor no armo un .xlsx: doy la misma plantilla en CSV, que Excel abre igual
    contenido = 'Nombre completo;Correo;Rol;Institución (opcional)\nMaría López Quispe;maria.lopez@correo.pe;Jurado;Colegio Santa Rosa\nCarlos Rojas Díaz;carlos.rojas@correo.pe;Organizador;\n'
    nombre = 'plantilla-usuarios.csv'
  }
  const ranking = /^\/resultados\/(\d+)\/(excel|pdf)$/.exec(rutaCompleta)
  if (ranking) {
    const concurso = concursoDe(ranking[1])
    const filas = rankingDe(concurso.id)
    contenido = ['Puesto;Proyecto;Participantes;Categoría;Evaluaciones;Promedio %;Estado',
      ...filas.map((f) => `${f.puesto}º${f.empate ? ' (empate)' : ''};${f.titulo};${f.integrantes};${f.categoria};${f.evaluacionesEnviadas}/${f.juradosAsignados};${f.promedio};${f.estado}`)].join('\n')
    nombre = `ranking-${concurso.id}.csv`
  }
  return { blob: new Blob(['﻿' + contenido], { type: 'text/plain;charset=utf-8' }), nombre }
}

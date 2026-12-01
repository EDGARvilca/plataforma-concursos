import { useMemo, useState } from 'react'
import { api } from '../../servicios/api.js'
import Pagina from '../../componentes/Pagina.jsx'
import EncabezadoPagina from '../../componentes/EncabezadoPagina.jsx'
import Cargando from '../../componentes/Cargando.jsx'
import EstadoVacio from '../../componentes/EstadoVacio.jsx'
import Insignia from '../../componentes/Insignia.jsx'
import Mensaje from '../../componentes/Mensaje.jsx'
import { useCarga } from '../../componentes/useCarga.js'
import { useMostrarMas } from '../../componentes/useMostrarMas.jsx'
import ImportarLista from '../../componentes/ImportarLista.jsx'
import AvisoEnlaceDemo from '../../componentes/AvisoEnlaceDemo.jsx'

const ROLES = [
  { valor: 'ORGANIZER', texto: 'Organizador' },
  { valor: 'JUDGE', texto: 'Jurado' },
  { valor: 'PARTICIPANT', texto: 'Participante' },
  { valor: 'ADMIN', texto: 'Administrador' },
]

const NUEVO = { id: null, nombre: '', correo: '', clave: '', rol: 'JUDGE', institucionId: '', activo: true }

/** Gestión de usuarios y roles (WF18): lista con filtros y formulario lateral para crear o editar. */
export default function Usuarios() {
  const { datos: usuarios, cargando, error, recargar } = useCarga('/administracion/usuarios')
  const { datos: instituciones } = useCarga('/administracion/instituciones')
  const [edicion, setEdicion] = useState(NUEVO)
  const [texto, setTexto] = useState('')
  const [rol, setRol] = useState('')
  const [mensaje, setMensaje] = useState({ tipo: 'exito', texto: '' })
  // Por defecto se invita por correo y la persona crea su contraseña; ponerla uno mismo es la excepción
  const [ponerClave, setPonerClave] = useState(false)
  const [enlaceDemo, setEnlaceDemo] = useState('')

  const visibles = useMemo(() => (usuarios ?? []).filter((u) =>
    (!rol || u.rol === rol) && `${u.nombre} ${u.correo}`.toLowerCase().includes(texto.trim().toLowerCase())), [usuarios, texto, rol])
  const { visibles: usuariosEnPantalla, boton: botonMostrarMas } = useMostrarMas(visibles)

  async function guardar(evento) {
    evento.preventDefault()
    const cuerpo = {
      nombre: edicion.nombre, correo: edicion.correo, clave: edicion.clave, rol: edicion.rol,
      institucionId: edicion.institucionId ? Number(edicion.institucionId) : null, activo: edicion.activo,
    }
    try {
      setEnlaceDemo('')
      if (edicion.id) {
        await api.actualizar(`/administracion/usuarios/${edicion.id}`, cuerpo)
        setMensaje({ tipo: 'exito', texto: 'Usuario guardado correctamente' })
      } else if (ponerClave) {
        await api.enviar('/administracion/usuarios', cuerpo)
        setMensaje({ tipo: 'exito', texto: 'Usuario creado. Recuerda pasarle su contraseña por un medio seguro.' })
      } else {
        const invitado = await api.enviar('/administracion/usuarios/invitar', cuerpo)
        setMensaje({ tipo: 'exito', texto: `Invitación enviada a ${invitado.correo}. Le llegará un enlace para crear su contraseña.` })
        // En la versión sin servidor no salen correos: muestro el enlace para poder probarlo
        if (invitado.enlaceDemo) setEnlaceDemo(invitado.enlaceDemo)
      }
      setEdicion(NUEVO)
      await recargar()
    } catch (fallo) {
      setMensaje({ tipo: 'error', texto: fallo.message })
    }
  }

  async function reenviar(usuario) {
    try {
      const invitado = await api.enviar(`/administracion/usuarios/${usuario.id}/reenviar-invitacion`)
      setMensaje({ tipo: 'exito', texto: `Invitación reenviada a ${usuario.correo}` })
      setEnlaceDemo(invitado.enlaceDemo ?? '')
    } catch (fallo) {
      setMensaje({ tipo: 'error', texto: fallo.message })
    }
  }

  function editar(usuario) {
    setEdicion({ ...usuario, clave: '', institucionId: usuario.institucionId ?? '' })
  }

  return (
    <Pagina titulo="Usuarios">
      <EncabezadoPagina etiqueta="Administración" titulo="Gestión de usuarios" descripcion="Registro, roles y estado de los usuarios." />
      <Mensaje tipo={mensaje.tipo} texto={mensaje.texto || error} alCerrar={() => setMensaje({ ...mensaje, texto: '' })} />
      <AvisoEnlaceDemo enlace={enlaceDemo} />

      <div className="row g-3">
        <div className="col-xl-8">
          <div className="card"><div className="card-body">
            <div className="fila-filtros">
              <input type="search" className="form-control" placeholder="Buscar usuario…" value={texto} onChange={(e) => setTexto(e.target.value)} />
              <select className="form-select" value={rol} onChange={(e) => setRol(e.target.value)}>
                <option value="">Rol: todos</option>
                {ROLES.map((r) => <option key={r.valor} value={r.valor}>{r.texto}</option>)}
              </select>
            </div>
            {cargando ? <Cargando /> : visibles.length === 0 ? <EstadoVacio titulo="No hay registros todavía" /> : (
              <div className="table-responsive">
                <table className="table align-middle mb-0">
                  <thead><tr><th>Nombre</th><th>Correo</th><th>Rol</th><th>Institución</th><th>Estado</th><th /></tr></thead>
                  <tbody>
                    {usuariosEnPantalla.map((u) => (
                      <tr key={u.id}>
                        <td className="fw-semibold">{u.nombre}</td>
                        <td className="small">{u.correo}</td>
                        <td>{u.rolEtiqueta}</td>
                        <td className="small">{u.institucion || '—'}</td>
                        <td>
                          {u.invitacionPendiente
                            ? <Insignia texto="Invitación pendiente" clase="estado-evaluation" />
                            : <Insignia texto={u.activo ? 'Activo' : 'Inactivo'} clase={u.activo ? 'estado-open' : 'estado-draft'} />}
                        </td>
                        <td className="text-end text-nowrap">
                          {u.invitacionPendiente && (
                            <button className="btn btn-suave btn-sm me-1" type="button" onClick={() => reenviar(u)}>Reenviar</button>
                          )}
                          <button className="btn btn-outline-secondary btn-sm" type="button" onClick={() => editar(u)}>Editar</button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {botonMostrarMas}
              </div>
            )}
          </div></div>
        </div>

        <div className="col-xl-4">
          <form className="card" onSubmit={guardar}>
            <div className="card-body">
              <h2 className="h5">{edicion.id ? 'Editar usuario' : '+ Invitar usuario'}</h2>
              {!edicion.id && (
                <p className="small text-secondary">
                  {ponerClave
                    ? 'Tú defines la contraseña y se la pasas a la persona.'
                    : 'Le llega un correo con un enlace y la persona crea su propia contraseña.'}
                </p>
              )}
              <div className="mb-3">
                <label className="form-label" htmlFor="nombre">Nombre completo</label>
                <input id="nombre" className="form-control" required value={edicion.nombre} onChange={(e) => setEdicion({ ...edicion, nombre: e.target.value })} />
              </div>
              <div className="mb-3">
                <label className="form-label" htmlFor="correo">Correo</label>
                <input id="correo" type="email" className="form-control" required value={edicion.correo} onChange={(e) => setEdicion({ ...edicion, correo: e.target.value })} />
              </div>
              {(edicion.id || ponerClave) && (
                <div className="mb-3">
                  <label className="form-label" htmlFor="clave">{edicion.id ? 'Nueva contraseña (opcional)' : 'Contraseña'}</label>
                  <input id="clave" type="password" className="form-control" minLength={8} required={!edicion.id} value={edicion.clave}
                         onChange={(e) => setEdicion({ ...edicion, clave: e.target.value })} />
                </div>
              )}
              <div className="mb-3">
                <label className="form-label" htmlFor="rol">Rol</label>
                <select id="rol" className="form-select" value={edicion.rol} onChange={(e) => setEdicion({ ...edicion, rol: e.target.value })}>
                  {ROLES.filter((r) => edicion.id || ponerClave || r.valor !== 'PARTICIPANT')
                    .map((r) => <option key={r.valor} value={r.valor}>{r.texto}</option>)}
                </select>
                {!edicion.id && !ponerClave && (
                  <small className="text-secondary">Los participantes se invitan desde su concurso, así quedan inscritos en él.</small>
                )}
              </div>
              <div className="mb-3">
                <label className="form-label" htmlFor="institucion">Institución</label>
                <select id="institucion" className="form-select" value={edicion.institucionId} onChange={(e) => setEdicion({ ...edicion, institucionId: e.target.value })}>
                  <option value="">Sin institución</option>
                  {(instituciones ?? []).filter((i) => i.activa || i.id === edicion.institucionId).map((i) => <option key={i.id} value={i.id}>{i.nombre}</option>)}
                </select>
              </div>
              {(edicion.id || ponerClave) && (
                <div className="form-check form-switch mb-3">
                  <input id="activo" className="form-check-input" type="checkbox" checked={edicion.activo} onChange={(e) => setEdicion({ ...edicion, activo: e.target.checked })} />
                  <label className="form-check-label" htmlFor="activo">Usuario activo</label>
                </div>
              )}
              {!edicion.id && (
                <div className="form-check mb-3">
                  <input id="ponerClave" className="form-check-input" type="checkbox" checked={ponerClave} onChange={(e) => {
                    setPonerClave(e.target.checked)
                    // Al volver a "invitar", Participante ya no es una opción
                    if (!e.target.checked && edicion.rol === 'PARTICIPANT') setEdicion({ ...edicion, rol: 'JUDGE' })
                  }} />
                  <label className="form-check-label small" htmlFor="ponerClave">Prefiero ponerle yo la contraseña (sin correo)</label>
                </div>
              )}
              <div className="d-flex gap-2">
                <button className="btn btn-primary" type="submit">{edicion.id ? 'Guardar usuario' : ponerClave ? 'Crear usuario' : 'Enviar invitación'}</button>
                {edicion.id && <button className="btn btn-outline-secondary" type="button" onClick={() => setEdicion(NUEVO)}>Cancelar</button>}
              </div>
            </div>
          </form>
          <div className="card mt-3"><div className="card-body">
            <h2 className="h5">Importar desde Excel</h2>
            <ImportarLista descripcion="Para invitar a muchos jurados u organizadores a la vez. Columnas: nombre completo, correo, rol e institución (opcional). Los participantes se invitan desde su concurso."
                           rutaImportar="/administracion/usuarios/importar" rutaPlantilla="/administracion/usuarios/plantilla"
                           nombrePlantilla="plantilla-usuarios.xlsx" alTerminar={recargar} />
          </div></div>
        </div>
      </div>
    </Pagina>
  )
}
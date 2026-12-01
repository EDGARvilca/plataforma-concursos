import { useState } from 'react'
import { api, MODO_LOCAL } from '../../servicios/api.js'
import Mensaje from '../../componentes/Mensaje.jsx'
import Insignia from '../../componentes/Insignia.jsx'
import CodigoQR from '../../componentes/CodigoQR.jsx'
import ImportarLista from '../../componentes/ImportarLista.jsx'
import AvisoEnlaceDemo from '../../componentes/AvisoEnlaceDemo.jsx'
import { useCarga } from '../../componentes/useCarga.js'
import { useMostrarMas } from '../../componentes/useMostrarMas.jsx'
import { formatearFecha, formatearFechaHora } from '../../utilidades/formato.js'

/** Enlace completo para compartir. Sin servidor la app usa rutas con # (ver main.jsx). */
function enlaceDe(codigo) {
  const { origin, pathname } = window.location
  return MODO_LOCAL ? `${origin}${pathname}#/unirse/${codigo}` : `${origin}/unirse/${codigo}`
}

/** Copia al portapapeles; si el navegador no deja, por lo menos no se rompe nada. */
async function copiar(texto) {
  try {
    await navigator.clipboard.writeText(texto)
    return true
  } catch {
    return false
  }
}

/** Valores del formulario a partir de la invitación actual (o vacíos para una nueva). */
function valoresDe(invitacion, fechaCierre) {
  return {
    venceEn: invitacion ? invitacion.venceEn ?? '' : fechaCierre ?? '',
    maximoUsos: invitacion?.maximoUsos ?? '',
    dominio: invitacion?.dominio ?? '',
    requiereApoderado: invitacion?.requiereApoderado ?? false,
  }
}

/** Condiciones del código: fecha, cupo, dominio y si pide autorización del apoderado. */
function FormularioCondiciones({ inicial, textoBoton, aviso, alGuardar, alCancelar }) {
  const [datos, setDatos] = useState(inicial)
  const cambiar = (campo) => (e) => setDatos({ ...datos, [campo]: e.target.value })

  return (
    <form className="row g-2 align-items-end recuadro mx-0 mb-3" onSubmit={(evento) => {
      evento.preventDefault()
      alGuardar({
        venceEn: datos.venceEn || null,
        maximoUsos: datos.maximoUsos ? Number(datos.maximoUsos) : null,
        dominio: String(datos.dominio).trim() || null,
        requiereApoderado: datos.requiereApoderado,
      })
    }}>
      <div className="col-sm-4">
        <label className="form-label small" htmlFor="venceEn">Sirve hasta</label>
        <input id="venceEn" type="date" className="form-control" value={datos.venceEn} onChange={cambiar('venceEn')} />
      </div>
      <div className="col-sm-3">
        <label className="form-label small" htmlFor="maximoUsos">Máximo de inscritos</label>
        <input id="maximoUsos" type="number" min="1" className="form-control" placeholder="Sin tope"
               value={datos.maximoUsos} onChange={cambiar('maximoUsos')} />
      </div>
      <div className="col-sm-5">
        <label className="form-label small" htmlFor="dominio">Solo correos de (opcional)</label>
        <div className="input-group">
          <span className="input-group-text">@</span>
          <input id="dominio" className="form-control" placeholder="une.edu.pe" value={datos.dominio} onChange={cambiar('dominio')} />
        </div>
      </div>
      <div className="col-12">
        <div className="form-check">
          <input id="requiereApoderado" type="checkbox" className="form-check-input" checked={datos.requiereApoderado}
                 onChange={(e) => setDatos({ ...datos, requiereApoderado: e.target.checked })} />
          <label className="form-check-label small" htmlFor="requiereApoderado">
            Participan menores de edad: pedir el nombre y la autorización del padre, madre o apoderado
          </label>
        </div>
      </div>
      <div className="col-12 d-flex flex-wrap align-items-center gap-2">
        <button className="btn btn-primary" type="submit">{textoBoton}</button>
        {alCancelar && <button className="btn btn-outline-secondary" type="button" onClick={alCancelar}>Cancelar</button>}
        {aviso && <small className="text-secondary">{aviso}</small>}
      </div>
    </form>
  )
}

/** Fila de un inscrito, con la opción de retirarlo (y su proyecto) del concurso. */
/** Invitar a una persona por correo: si no tiene cuenta, le llega el enlace para crear su contraseña. */
function InvitarPorCorreo({ alInvitar }) {
  const [datos, setDatos] = useState({ nombre: '', correo: '' })
  return (
    <form className="row g-2 align-items-end mb-3" onSubmit={async (evento) => {
      evento.preventDefault()
      if (await alInvitar(datos)) setDatos({ nombre: '', correo: '' })
    }}>
      <div className="col-sm-5">
        <label className="form-label small" htmlFor="invitado-nombre">Nombre completo</label>
        <input id="invitado-nombre" className="form-control" required minLength={3} maxLength={120}
               value={datos.nombre} onChange={(e) => setDatos({ ...datos, nombre: e.target.value })} />
      </div>
      <div className="col-sm-5">
        <label className="form-label small" htmlFor="invitado-correo">Correo</label>
        <input id="invitado-correo" type="email" className="form-control" required
               value={datos.correo} onChange={(e) => setDatos({ ...datos, correo: e.target.value })} />
      </div>
      <div className="col-sm-2">
        <button className="btn btn-primary w-100" type="submit">Invitar</button>
      </div>
    </form>
  )
}

function FilaInscrito({ persona, alRetirar, alReenviar }) {
  const [retirando, setRetirando] = useState(false)
  const [conProyecto, setConProyecto] = useState(true)

  let estado
  if (persona.retirado) estado = <Insignia texto="Retirado" clase="estado-closed" />
  else if (!persona.activo) estado = <Insignia texto="Cuenta desactivada" clase="estado-closed" />
  else if (persona.invitacionPendiente) estado = <Insignia texto="Invitación pendiente" clase="estado-evaluation" />
  else if (!persona.correoVerificado) estado = <Insignia texto="Falta confirmar correo" clase="estado-evaluation" />
  else estado = <Insignia texto="Inscrito" clase="estado-open" />

  return (
    <>
      <tr className={persona.retirado ? 'text-secondary' : ''}>
        <td>
          <span className="fw-semibold">{persona.nombre}</span>
          {persona.apoderado && <small className="d-block text-secondary">Autoriza: {persona.apoderado}</small>}
          <small className="d-block text-secondary">{persona.invitacionId ? 'Entró con el código' : 'Invitado por correo'}</small>
        </td>
        <td className="small">{persona.correo}</td>
        <td className="small">{persona.registradoEn ? formatearFechaHora(persona.registradoEn) : '—'}</td>
        <td>{estado}{persona.tieneProyecto && <small className="d-block text-secondary">Con proyecto</small>}</td>
        <td className="text-end text-nowrap">
          {!persona.retirado && persona.invitacionPendiente && (
            <button type="button" className="btn btn-sm btn-suave me-1" onClick={() => alReenviar(persona)}>Reenviar</button>
          )}
          {!persona.retirado && !retirando && (
            <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => setRetirando(true)}>Retirar</button>
          )}
        </td>
      </tr>
      {retirando && (
        <tr>
          <td colSpan={5}>
            <div className="alert alert-warning mb-0 small">
              <strong>¿Retirar a {persona.nombre} de este concurso?</strong> Ya no lo verá, su cupo queda libre y no podrá
              volver a entrar con el código. Su cuenta sigue funcionando para otros concursos.
              {persona.tieneProyecto && (
                <div className="form-check mt-2">
                  <input id={`proyecto-${persona.id}`} type="checkbox" className="form-check-input"
                         checked={conProyecto} onChange={(e) => setConProyecto(e.target.checked)} />
                  <label className="form-check-label" htmlFor={`proyecto-${persona.id}`}>
                    Retirar también su proyecto (se borran sus calificaciones; no se puede deshacer)
                  </label>
                </div>
              )}
              <div className="d-flex gap-2 mt-2">
                <button type="button" className="btn btn-sm btn-danger"
                        onClick={() => alRetirar(persona, persona.tieneProyecto && conProyecto)}>Sí, retirar</button>
                <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => setRetirando(false)}>Cancelar</button>
              </div>
            </div>
          </td>
        </tr>
      )}
    </>
  )
}

/**
 * Código de invitación del concurso: el organizador lo comparte y los participantes se registran solos.
 * También muestra quién entró con él, por si alguien se coló.
 */
export default function InvitacionParticipantes({ concurso }) {
  const ruta = `/concursos/${concurso.id}/invitacion`
  const { datos, error, recargar } = useCarga(ruta)
  const [mensaje, setMensaje] = useState({ tipo: 'exito', texto: '' })
  // null, 'condiciones' o 'nuevo': qué formulario está abierto
  const [editando, setEditando] = useState(null)
  const [enlaceDemo, setEnlaceDemo] = useState('')
  const { visibles: inscritosEnPantalla, boton: botonMostrarMas } = useMostrarMas(datos?.registrados ?? [])

  /** Corre la acción, avisa el resultado y recarga. Devuelve true si salió bien. */
  async function ejecutar(accion, textoExito) {
    try {
      const respuesta = await accion()
      setEnlaceDemo(respuesta?.enlaceDemo ?? '')
      setMensaje({ tipo: 'exito', texto: textoExito })
      setEditando(null)
      await recargar()
      return true
    } catch (fallo) {
      setMensaje({ tipo: 'error', texto: fallo.message })
      return false
    }
  }

  async function copiarYAvisar(texto, que) {
    const listo = await copiar(texto)
    setMensaje(listo ? { tipo: 'exito', texto: `${que} copiado` } : { tipo: 'error', texto: 'Tu navegador no dejó copiar; selecciónalo y cópialo a mano' })
  }

  if (error) return <section className="card mb-3"><div className="card-body"><Mensaje texto={error} /></div></section>
  if (!datos) return null

  const { invitacion, registrados } = datos
  const enlace = invitacion ? enlaceDe(invitacion.codigo) : ''
  // Los que aún no confirman apartan su cupo 48 horas; si no confirman, se borran solos
  const delCodigo = invitacion ? registrados.filter((p) => p.invitacionId === invitacion.id && !p.retirado) : []
  const porConfirmar = delCodigo.filter((p) => !p.correoVerificado).length

  return (
    <section className="card mb-3">
      <div className="card-body">
        <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
          <div>
            <h2 className="h5 mb-0">Invitación de participantes</h2>
            <p className="text-secondary small mb-0">
              Comparte este código, el enlace o el QR y cada participante crea su propia cuenta. Siempre entran como participantes de este concurso.
            </p>
          </div>
          {invitacion && (
            <Insignia texto={invitacion.disponible ? 'Activo' : 'No disponible'} clase={invitacion.disponible ? 'estado-open' : 'estado-closed'} />
          )}
        </div>

        <Mensaje tipo={mensaje.tipo} texto={mensaje.texto} alCerrar={() => setMensaje({ ...mensaje, texto: '' })} />
        <AvisoEnlaceDemo enlace={enlaceDemo} />

        {invitacion ? (
          <>
            {!invitacion.disponible && <div className="alert alert-warning py-2 small">{invitacion.motivo}</div>}
            <div className="row g-3 mb-3">
              <div className="col-sm-auto mx-auto">
                <CodigoQR texto={enlace} codigo={invitacion.codigo} titulo={concurso.nombre} />
              </div>
              <div className="col-sm">
                <small className="etiqueta-seccion">Código</small>
                <div className="d-flex align-items-center gap-2 mb-3">
                  <span className="codigo-invitacion fs-3">{invitacion.codigo}</span>
                  <button type="button" className="btn btn-sm btn-outline-secondary"
                          onClick={() => copiarYAvisar(invitacion.codigo, 'Código')}>Copiar</button>
                </div>
                <small className="etiqueta-seccion">Enlace directo</small>
                <div className="input-group mb-3">
                  <input className="form-control form-control-sm" readOnly value={enlace} aria-label="Enlace de invitación"
                         onFocus={(e) => e.target.select()} />
                  <button type="button" className="btn btn-sm btn-primary" onClick={() => copiarYAvisar(enlace, 'Enlace')}>Copiar</button>
                </div>
                <div className="d-flex flex-wrap gap-3 small text-secondary">
                  <span>
                    <strong className="text-body">{invitacion.usos - porConfirmar}</strong> inscritos
                    {porConfirmar > 0 && <> · <strong className="text-body">{porConfirmar}</strong> por confirmar</>}
                    {invitacion.maximoUsos ? ` · cupo ${invitacion.usos} de ${invitacion.maximoUsos}` : ''}
                  </span>
                  <span>{invitacion.venceEn ? `Sirve hasta el ${formatearFecha(invitacion.venceEn)}` : 'Sin fecha de vencimiento'}</span>
                  <span>{invitacion.dominio ? `Solo correos @${invitacion.dominio}` : 'Acepta cualquier correo'}</span>
                  {invitacion.requiereApoderado && <span>Pide autorización del apoderado</span>}
                </div>
                {porConfirmar > 0 && (
                  <small className="d-block text-secondary mt-1">
                    Quien no confirma su correo en 48 horas se borra solo y su cupo vuelve a quedar libre.
                  </small>
                )}
              </div>
            </div>

            <div className="d-flex flex-wrap gap-2 mb-3">
              <button type="button" className="btn btn-suave" onClick={() => setEditando(editando === 'condiciones' ? null : 'condiciones')}>
                Editar condiciones
              </button>
              <button type="button" className="btn btn-outline-secondary" onClick={() => setEditando(editando === 'nuevo' ? null : 'nuevo')}>
                Cambiar código
              </button>
              <button type="button" className="btn btn-outline-danger"
                      onClick={() => window.confirm('Nadie más podrá registrarse con este código, ni con su enlace o QR. ¿Desactivarlo?')
                        && ejecutar(() => api.actualizar(`${ruta}/desactivar`), 'Código desactivado')}>
                Desactivar
              </button>
            </div>

            {editando === 'condiciones' && (
              <FormularioCondiciones inicial={valoresDe(invitacion)} textoBoton="Guardar cambios"
                                     aviso="El código, el enlace y el QR siguen siendo los mismos."
                                     alCancelar={() => setEditando(null)}
                                     alGuardar={(cuerpo) => ejecutar(() => api.actualizar(`${ruta}/condiciones`, cuerpo), 'Condiciones actualizadas')} />
            )}
            {editando === 'nuevo' && (
              <>
                <div className="alert alert-warning small py-2">
                  <strong>Ojo:</strong> el código actual, su enlace y su QR dejarán de funcionar, incluidos los afiches que ya imprimiste.
                  Úsalo solo si el código se filtró. Para cambiar el cupo o la fecha usa «Editar condiciones».
                </div>
                <FormularioCondiciones inicial={valoresDe(invitacion)} textoBoton="Sí, generar un código nuevo"
                                       alCancelar={() => setEditando(null)}
                                       alGuardar={(cuerpo) => ejecutar(() => api.enviar(ruta, cuerpo), 'Código nuevo generado')} />
              </>
            )}
          </>
        ) : !['DRAFT', 'OPEN'].includes(concurso.estado) ? (
          <p className="text-secondary small mb-0">Las inscripciones de este concurso ya terminaron, así que no hace falta un código.</p>
        ) : (
          <FormularioCondiciones inicial={valoresDe(null, concurso.fechaCierre)} textoBoton="Generar código"
                                 alGuardar={(cuerpo) => ejecutar(() => api.enviar(ruta, cuerpo), 'Código generado, ya puedes compartirlo')} />
        )}

        {['DRAFT', 'OPEN'].includes(concurso.estado) && (
          <details className="recuadro mt-3">
            <summary className="fw-semibold" style={{ cursor: 'pointer' }}>Invitar por correo o con una lista de Excel</summary>
            <p className="small text-secondary mt-2">
              Para inscribir tú mismo a los participantes (por ejemplo, todo un salón). No ocupan cupos del código.
              A quien no tiene cuenta le llega un enlace para crear su contraseña; quien ya tiene, recibe un aviso.
            </p>
            <InvitarPorCorreo alInvitar={(datos) => ejecutar(() => api.enviar(`${ruta}/participantes`, datos),
              `Invitación enviada a ${datos.correo}`)} />
            <ImportarLista descripcion="Columnas: nombre completo y correo."
                           rutaImportar={`${ruta}/participantes/importar`} rutaPlantilla={`${ruta}/participantes/plantilla`}
                           nombrePlantilla="plantilla-participantes.xlsx" alTerminar={recargar} />
          </details>
        )}

        {registrados.length > 0 && (
          <>
            <h3 className="h6 mt-4">Inscritos ({registrados.length})</h3>
            <div className="table-responsive">
              <table className="table table-sm align-middle mb-0">
                <thead><tr><th>Nombre</th><th>Correo</th><th>Fecha</th><th>Estado</th><th /></tr></thead>
                <tbody>
                  {inscritosEnPantalla.map((persona) => (
                    <FilaInscrito key={persona.id} persona={persona}
                                  alReenviar={(p) => ejecutar(() => api.enviar(`${ruta}/registrados/${p.id}/reenviar`),
                                    `Invitación reenviada a ${p.correo}`)}
                                  alRetirar={(p, conProyecto) => ejecutar(
                                    () => api.actualizar(`${ruta}/registrados/${p.id}/retirar`, { retirarProyecto: conProyecto }),
                                    conProyecto ? `${p.nombre} y su proyecto fueron retirados` : `${p.nombre} fue retirado del concurso`)} />
                  ))}
                </tbody>
              </table>
              {botonMostrarMas}
            </div>
          </>
        )}
      </div>
    </section>
  )
}

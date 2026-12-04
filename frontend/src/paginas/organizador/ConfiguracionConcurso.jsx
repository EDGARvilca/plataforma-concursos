import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../../servicios/api.js'
import { useSesion } from '../../contexto/ContextoSesion.jsx'
import Pagina from '../../componentes/Pagina.jsx'
import EncabezadoPagina from '../../componentes/EncabezadoPagina.jsx'
import Cargando from '../../componentes/Cargando.jsx'
import Insignia from '../../componentes/Insignia.jsx'
import Mensaje from '../../componentes/Mensaje.jsx'
import { useCarga } from '../../componentes/useCarga.js'
import InvitacionParticipantes from './InvitacionParticipantes.jsx'
import HistorialCambios from '../../componentes/HistorialCambios.jsx'
import { claseEstadoConcurso, formatearNumero, formatearRango } from '../../utilidades/formato.js'

const NOMBRE_FASE = {
  DRAFT: 'Borrador',
  OPEN: 'Inscripciones abiertas',
  EVALUATION: 'En evaluación',
  CLOSED: 'Cerrado',
}

// Mismo orden que ReglasDeFase en el servidor: solo se avanza (y de Abierto se puede volver a Borrador)
const SIGUIENTES = {
  DRAFT: ['OPEN'],
  OPEN: ['EVALUATION', 'DRAFT'],
  EVALUATION: ['CLOSED'],
  CLOSED: [],
}

/** Fases a las que se puede pasar desde la actual. Un administrador puede reabrir un concurso cerrado. */
function fasesPosibles(actual, esAdmin) {
  const siguientes = [...SIGUIENTES[actual]]
  if (actual === 'CLOSED' && esAdmin) siguientes.push('EVALUATION')
  return siguientes
}

/**
 * Zona para borrar un concurso creado por error. Solo sale en Borrador; igual el servidor revisa
 * que no tenga inscritos ni proyectos. Pido escribir el nombre para que nadie lo borre de un clic.
 */
function EliminarConcurso({ concurso, alEliminar, alFallar }) {
  const [confirmacion, setConfirmacion] = useState('')
  const [enviando, setEnviando] = useState(false)
  const coincide = confirmacion.trim().toLowerCase() === concurso.nombre.trim().toLowerCase()

  async function eliminar(evento) {
    evento.preventDefault()
    setEnviando(true)
    try {
      await api.eliminar(`/concursos/${concurso.id}`, { confirmacion })
      alEliminar()
    } catch (fallo) {
      alFallar(fallo.message)
      setEnviando(false)
    }
  }

  return (
    <section className="card border-danger mt-3">
      <div className="card-body">
        <h2 className="h5 text-danger">Eliminar concurso</h2>
        <p className="text-secondary small">
          Úsalo solo si creaste el concurso por error. Se borran sus categorías, la rúbrica, los códigos de invitación
          y las bases. Solo funciona mientras está en Borrador y no tiene inscritos ni proyectos. No se puede deshacer.
        </p>
        <form className="d-flex flex-wrap gap-2" onSubmit={eliminar}>
          <input className="form-control" style={{ maxWidth: 420 }} value={confirmacion}
                 onChange={(e) => setConfirmacion(e.target.value)}
                 placeholder={`Escribe «${concurso.nombre}» para confirmar`}
                 aria-label="Nombre del concurso para confirmar" />
          <button className="btn btn-danger" type="submit" disabled={!coincide || enviando}>
            {enviando ? 'Eliminando…' : 'Eliminar concurso'}
          </button>
        </form>
      </div>
    </section>
  )
}

function ItemLista({ listo, texto }) {
  return (
    <li>
      <span className={`check-marca ${listo ? 'ok' : 'pendiente'}`}>{listo ? '✓' : '!'}</span>
      <span>{texto}</span>
    </li>
  )
}

function Atajo({ para, etiqueta, valor, detalle }) {
  return (
    <div className="col-6 col-lg-3">
      <Link to={para} className="atajo">
        <div className="card"><div className="card-body">
          <small className="etiqueta-seccion">{etiqueta}</small>
          <div className="cifra-metrica">{valor}</div>
          <small className="text-secondary">{detalle}</small>
        </div></div>
      </Link>
    </div>
  )
}

/** Panel de configuración del concurso (WF06): atajos, lista de verificación, estado y bases. */
export default function ConfiguracionConcurso() {
  const { id } = useParams()
  const { usuario } = useSesion()
  const navegar = useNavigate()
  const { datos, cargando, error, recargar } = useCarga(`/concursos/${id}`)
  const [mensaje, setMensaje] = useState({ tipo: 'exito', texto: '' })
  const [estadoNuevo, setEstadoNuevo] = useState('')
  const [organizadorId, setOrganizadorId] = useState('')

  async function ejecutar(accion, textoExito) {
    try {
      await accion()
      setMensaje({ tipo: 'exito', texto: textoExito })
      await recargar()
    } catch (fallo) {
      setMensaje({ tipo: 'error', texto: fallo.message })
    }
  }

  if (cargando && !datos) return <Pagina titulo="Configuración del concurso"><Cargando /></Pagina>
  if (error) return <Pagina titulo="Configuración del concurso"><Mensaje texto={error} /></Pagina>

  const { concurso, lista, progreso, organizadores } = datos
  const posibles = fasesPosibles(concurso.estado, usuario.rol === 'ADMIN')
  const destino = posibles.includes(estadoNuevo) ? estadoNuevo : posibles[0]

  return (
    <Pagina titulo="Configuración del concurso">
      <EncabezadoPagina etiqueta="Panel de preparación" titulo={concurso.nombre} descripcion={concurso.descripcion}>
        <Link className="btn btn-outline-secondary" to={`/concursos/${id}/editar`}>Editar información</Link>
        <Link className="btn btn-primary" to={`/resultados/${id}`}>Ver resultados</Link>
      </EncabezadoPagina>

      <div className="d-flex flex-wrap align-items-center gap-2 mb-3 small text-secondary">
        <Insignia texto={concurso.estadoEtiqueta} clase={claseEstadoConcurso(concurso.estado)} />
        <span>{formatearRango(concurso.fechaInicio, concurso.fechaCierre)}</span>
        <span>{concurso.organizador ? `Organiza: ${concurso.organizador}` : 'Sin organizador'}</span>
      </div>

      <Mensaje tipo={mensaje.tipo} texto={mensaje.texto} alCerrar={() => setMensaje({ ...mensaje, texto: '' })} />

      <section className="row g-3 mb-3">
        <Atajo para={`/concursos/${id}/categorias`} etiqueta="Categorías" valor={lista.categorias} detalle="Configurar áreas o líneas" />
        <Atajo para={`/concursos/${id}/rubrica`} etiqueta="Rúbrica" valor={`${formatearNumero(lista.pesoRubrica, 0)}%`} detalle="Criterios y pesos" />
        <Atajo para={`/proyectos?concursoId=${id}`} etiqueta="Proyectos" valor={lista.proyectos} detalle="Proyectos inscritos" />
        <Atajo para={`/concursos/${id}/asignaciones`} etiqueta="Jurados" valor={lista.asignaciones} detalle="Asignaciones activas" />
      </section>

      <div className="row g-3 mb-3">
        <div className="col-lg-6">
          <div className="card h-100"><div className="card-body">
            <h2 className="h5">Checklist de configuración</h2>
            <ul className="checklist">
              <ItemLista listo={lista.categoriasListas} texto="Categorías creadas" />
              <ItemLista listo={lista.rubricaLista} texto="Rúbrica con peso total 100%" />
              <ItemLista listo={lista.proyectosListos} texto="Proyectos registrados" />
              <ItemLista listo={lista.juradosListos} texto={`Cada proyecto con al menos ${lista.minimoJurados} jurado(s)`} />
            </ul>
            <div className="d-flex justify-content-between align-items-baseline mt-3">
              <small className="etiqueta-seccion mb-0">Avance de evaluación</small>
              <strong>{formatearNumero(progreso.avance, 1)}%</strong>
            </div>
            <div className="progress mt-2" role="progressbar" style={{ height: 8 }}>
              <div className="progress-bar" style={{ width: `${progreso.avance}%` }} />
            </div>
          </div></div>
        </div>

        <div className="col-lg-6">
          <div className="card h-100"><div className="card-body">
            <h2 className="h5">Fase de la convocatoria</h2>
            <p className="text-secondary small">
              Orden: Borrador → Inscripciones abiertas → En evaluación → Cerrado. Para evaluar, la rúbrica debe sumar 100 %
              y cada proyecto tener su mínimo de jurados. Al cerrar se publican los resultados.
            </p>
            {posibles.length === 0 ? (
              <p className="small mb-4"><strong>Concurso cerrado.</strong> Los resultados ya están publicados.</p>
            ) : (
              <div className="d-flex gap-2 mb-4">
                <select className="form-select" value={destino} onChange={(e) => setEstadoNuevo(e.target.value)} aria-label="Nueva fase">
                  {posibles.map((fase) => (
                    <option key={fase} value={fase}>
                      {concurso.estado === 'CLOSED' ? `Reabrir: ${NOMBRE_FASE[fase]}` : `Pasar a: ${NOMBRE_FASE[fase]}`}
                    </option>
                  ))}
                </select>
                <button className="btn btn-suave text-nowrap" type="button"
                        onClick={() => window.confirm(`¿Pasar el concurso a «${NOMBRE_FASE[destino]}»?${destino === 'CLOSED' ? ' Se publicarán los resultados y ya no se podrá calificar.' : ''}`)
                          && ejecutar(() => api.actualizar(`/concursos/${id}/estado`, { estado: destino }), 'Fase actualizada')}>
                  Cambiar fase
                </button>
              </div>
            )}

            <h2 className="h5">Bases de la convocatoria</h2>
            {concurso.tieneBases ? (
              <div className="archivo my-2">
                <span className="archivo-icono">PDF</span>
                <div className="flex-grow-1 overflow-hidden"><strong className="small">{concurso.nombreBases}</strong></div>
                <button className="btn btn-sm btn-outline-secondary" type="button"
                        onClick={() => api.descargar(`/concursos/${id}/bases`, 'bases.pdf')}>Descargar</button>
              </div>
            ) : <p className="text-secondary small">Aún no se publican las bases.</p>}
            <form className="d-flex gap-2" onSubmit={(evento) => {
              evento.preventDefault()
              const formulario = new FormData()
              formulario.append('archivo', evento.target.archivo.files[0])
              ejecutar(() => api.subir(`/concursos/${id}/bases`, formulario), 'Bases publicadas')
              evento.target.reset()
            }}>
              <input type="file" name="archivo" className="form-control" accept=".pdf,.doc,.docx" required />
              <button className="btn btn-primary" type="submit">{concurso.tieneBases ? 'Actualizar' : 'Publicar'}</button>
            </form>
          </div></div>
        </div>
      </div>

      <InvitacionParticipantes concurso={concurso} />

      <HistorialCambios ruta={`/concursos/${id}/historial`} />

      {usuario.rol === 'ADMIN' && (
        <section className="card">
          <div className="card-body d-flex flex-wrap justify-content-between align-items-center gap-3">
            <div>
              <h2 className="h5 mb-0">Responsable de la convocatoria</h2>
              <p className="text-secondary small mb-0">Asigna la gestión diaria a un organizador.</p>
            </div>
            <div className="d-flex gap-2">
              <select className="form-select" value={organizadorId || concurso.organizadorId || ''}
                      onChange={(e) => setOrganizadorId(e.target.value)}>
                <option value="">Seleccionar organizador</option>
                {organizadores.map((o) => <option key={o.id} value={o.id}>{o.nombre} · {o.correo}</option>)}
              </select>
              <button className="btn btn-suave text-nowrap" type="button" disabled={!organizadorId}
                      onClick={() => ejecutar(() => api.actualizar(`/concursos/${id}/organizador`, { organizadorId: Number(organizadorId) }), 'Responsable actualizado')}>
                Guardar
              </button>
            </div>
          </div>
        </section>
      )}

      {concurso.estado === 'DRAFT' && (
        <EliminarConcurso concurso={concurso}
                          alEliminar={() => navegar('/concursos', { replace: true })}
                          alFallar={(texto) => setMensaje({ tipo: 'error', texto })} />
      )}
    </Pagina>
  )
}
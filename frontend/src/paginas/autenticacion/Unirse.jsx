import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../../servicios/api.js'
import Mensaje from '../../componentes/Mensaje.jsx'
import Logo from '../../componentes/Logo.jsx'
import PanelHistoria from './PanelHistoria.jsx'
import CamposApoderado from '../../componentes/CamposApoderado.jsx'
import { formatearFecha } from '../../utilidades/formato.js'

/** Marco de las pantallas de acceso: panel verde a la izquierda y tarjeta a la derecha. */
function MarcoAcceso({ children }) {
  return (
    <div className="container-fluid pagina-acceso">
      <div className="row min-vh-100">
        <PanelHistoria />
        <section className="col-lg-5 d-flex align-items-center justify-content-center p-3">
          <div className="card tarjeta-acceso w-100">
            <div className="card-body p-4 p-md-5">
              <div className="d-lg-none text-center mb-4"><Logo tamano={56} /></div>
              {children}
              <div className="text-center mt-3"><Link to="/ingreso" className="small">← Ya tengo cuenta, iniciar sesión</Link></div>
            </div>
          </div>
        </section>
      </div>
    </div>
  )
}

/** Paso 1: escribir el código (si no vino en el enlace). */
function PedirCodigo() {
  const navegar = useNavigate()
  const [codigo, setCodigo] = useState('')
  return (
    <form onSubmit={(evento) => { evento.preventDefault(); navegar(`/unirse/${encodeURIComponent(codigo.trim())}`) }}>
      <p className="text-secondary">Escribe el código que te compartió el organizador del concurso.</p>
      <div className="mb-3">
        <label className="form-label" htmlFor="codigo">Código del concurso</label>
        <input id="codigo" className="form-control form-control-lg text-uppercase text-center codigo-invitacion"
               placeholder="XXXX-XXXX" autoComplete="off" required maxLength={20}
               value={codigo} onChange={(e) => setCodigo(e.target.value)} />
      </div>
      <button className="btn btn-primary w-100" type="submit">Continuar</button>
    </form>
  )
}

/** Paso 2: datos de la persona. El rol no se elige: el código siempre crea una cuenta de participante. */
function FormularioRegistro({ invitacion, alRegistrarse }) {
  const [datos, setDatos] = useState({ nombre: '', correo: '', clave: '', confirmacion: '', aceptaPrivacidad: false })
  const [apoderado, setApoderado] = useState({ apoderado: '', autorizaApoderado: false })
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const cambiar = (campo) => (e) => setDatos({ ...datos, [campo]: e.target.value })

  async function enviar(evento) {
    evento.preventDefault()
    setError('')
    if (datos.clave !== datos.confirmacion) {
      setError('Las contraseñas no coinciden')
      return
    }
    setEnviando(true)
    try {
      alRegistrarse(await api.enviar('/autenticacion/unirse', { codigo: invitacion.codigo, ...datos, ...apoderado }))
    } catch (fallo) {
      setError(fallo.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <>
      <div className="recuadro mb-3">
        <small className="d-block text-secondary">Te estás inscribiendo a</small>
        <strong className="d-block">{invitacion.concurso}</strong>
        {invitacion.fechaCierre && <small className="text-secondary">Inscripciones hasta el {formatearFecha(invitacion.fechaCierre)}</small>}
      </div>
      <Mensaje texto={error} />
      <form onSubmit={enviar}>
        <div className="mb-3">
          <label className="form-label" htmlFor="nombre">Nombre completo</label>
          <input id="nombre" className="form-control" autoComplete="name" required minLength={3} maxLength={120}
                 value={datos.nombre} onChange={cambiar('nombre')} />
        </div>
        <div className="mb-3">
          <label className="form-label" htmlFor="correo">Correo electrónico</label>
          <input id="correo" type="email" className="form-control" autoComplete="email" required maxLength={160}
                 placeholder={invitacion.dominio ? `tu.nombre@${invitacion.dominio}` : 'usuario@correo.com'}
                 value={datos.correo} onChange={cambiar('correo')} />
          {invitacion.dominio && <small className="text-secondary">Solo se aceptan correos @{invitacion.dominio}</small>}
        </div>
        <div className="row g-2 mb-3">
          <div className="col-sm-6">
            <label className="form-label" htmlFor="clave">Contraseña</label>
            <input id="clave" type="password" className="form-control" autoComplete="new-password" required minLength={8}
                   value={datos.clave} onChange={cambiar('clave')} />
          </div>
          <div className="col-sm-6">
            <label className="form-label" htmlFor="confirmacion">Repítela</label>
            <input id="confirmacion" type="password" className="form-control" autoComplete="new-password" required minLength={8}
                   value={datos.confirmacion} onChange={cambiar('confirmacion')} />
          </div>
          <small className="text-secondary">Mínimo 8 caracteres.</small>
        </div>
        {invitacion.requiereApoderado && <CamposApoderado valor={apoderado} alCambiar={setApoderado} />}
        <div className="form-check mb-3">
          <input id="aceptaPrivacidad" type="checkbox" className="form-check-input" required
                 checked={datos.aceptaPrivacidad} onChange={(e) => setDatos({ ...datos, aceptaPrivacidad: e.target.checked })} />
          <label className="form-check-label small" htmlFor="aceptaPrivacidad">
            Acepto el tratamiento de mis datos según la{' '}
            <Link to="/privacidad" target="_blank" rel="noopener">política de privacidad</Link>.
          </label>
        </div>
        <button className="btn btn-primary w-100" type="submit" disabled={enviando}>
          {enviando ? 'Creando tu cuenta…' : 'Crear mi cuenta'}
        </button>
      </form>
    </>
  )
}

/** Paso 3: listo. Con servidor toca confirmar el correo; sin servidor la cuenta ya funciona. */
function Registrado({ respuesta }) {
  if (respuesta.sinCorreo) {
    return (
      <>
        <Mensaje tipo="exito" texto="¡Listo! Tu cuenta ya está creada." />
        <p className="text-secondary">En esta versión de prueba no se envían correos, así que puedes entrar de una vez.</p>
        <Link className="btn btn-primary w-100"
              to={`/ingreso?correo=${encodeURIComponent(respuesta.correo)}&concurso=${respuesta.concursoId}`}>
          Iniciar sesión
        </Link>
      </>
    )
  }
  return (
    <>
      <Mensaje tipo="exito" texto="¡Listo! Ya casi terminamos." />
      <p>Te enviamos un correo a <strong>{respuesta.correo}</strong> con un enlace para confirmar tu cuenta.</p>
      <p className="text-secondary small mb-0">
        El enlace vence en 48 horas. Si no lo ves, revisa la carpeta de spam o pide uno nuevo desde el inicio de sesión.
      </p>
    </>
  )
}

/** Registro de participantes con el código de un concurso: /unirse o /unirse/XXXX-XXXX. */
export default function Unirse() {
  const { codigo } = useParams()
  const [invitacion, setInvitacion] = useState(null)
  const [error, setError] = useState('')
  const [respuesta, setRespuesta] = useState(null)

  useEffect(() => {
    if (!codigo) return
    let vigente = true
    setInvitacion(null)
    setError('')
    api.obtener(`/autenticacion/invitacion/${encodeURIComponent(codigo)}`)
      .then((datos) => { if (vigente) setInvitacion(datos) })
      .catch((fallo) => { if (vigente) setError(fallo.message) })
    return () => { vigente = false }
  }, [codigo])

  let contenido
  if (respuesta) contenido = <Registrado respuesta={respuesta} />
  else if (!codigo) contenido = <PedirCodigo />
  else if (error) {
    contenido = (
      <>
        <Mensaje texto={error} />
        <Link className="btn btn-outline-secondary w-100" to="/unirse">Probar con otro código</Link>
      </>
    )
  } else if (!invitacion) contenido = <p className="text-secondary">Revisando el código…</p>
  else contenido = <FormularioRegistro invitacion={invitacion} alRegistrarse={setRespuesta} />

  return (
    <MarcoAcceso>
      <span className="etiqueta-seccion">Inscripción de participantes</span>
      <h1 className="h2">Unirme a un concurso</h1>
      {contenido}
    </MarcoAcceso>
  )
}

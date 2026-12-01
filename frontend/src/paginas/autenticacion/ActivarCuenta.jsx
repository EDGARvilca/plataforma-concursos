import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../../servicios/api.js'
import Mensaje from '../../componentes/Mensaje.jsx'
import MarcoAcceso from './MarcoAcceso.jsx'
import CamposApoderado from '../../componentes/CamposApoderado.jsx'

/**
 * Página a la que lleva el correo de invitación del administrador.
 * La persona (jurado, organizador...) ve con qué rol la invitaron y crea su propia contraseña.
 */
export default function ActivarCuenta() {
  const [parametros] = useSearchParams()
  const token = parametros.get('token') ?? ''
  const navegar = useNavigate()
  const [invitacion, setInvitacion] = useState(null)
  const [error, setError] = useState('')
  const [clave, setClave] = useState('')
  const [confirmacion, setConfirmacion] = useState('')
  const [aceptaPrivacidad, setAceptaPrivacidad] = useState(false)
  const [apoderado, setApoderado] = useState({ apoderado: '', autorizaApoderado: false })
  const [enviando, setEnviando] = useState(false)

  useEffect(() => {
    api.obtener(`/autenticacion/activacion?token=${encodeURIComponent(token)}`)
      .then(setInvitacion)
      .catch((fallo) => setError(fallo.message))
  }, [token])

  async function activar(evento) {
    evento.preventDefault()
    setError('')
    if (clave !== confirmacion) {
      setError('Las contraseñas no coinciden')
      return
    }
    setEnviando(true)
    try {
      const respuesta = await api.enviar('/autenticacion/activar', { token, clave, confirmacion, aceptaPrivacidad, ...apoderado })
      navegar(`/ingreso?activada&correo=${encodeURIComponent(respuesta.correo)}`, { replace: true })
    } catch (fallo) {
      setError(fallo.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <MarcoAcceso>
      <span className="etiqueta-seccion">Invitación</span>
      <h1 className="h2">Activar mi cuenta</h1>
      <Mensaje texto={error} />
      {!invitacion && !error && <p className="text-secondary">Revisando el enlace…</p>}
      {invitacion && (
        <>
          <div className="recuadro mb-3">
            <small className="d-block text-secondary">Hola, {invitacion.nombre}. Te invitaron como</small>
            <strong className="d-block">{invitacion.rol}</strong>
            <small className="text-secondary">Tu correo de acceso: {invitacion.correo}</small>
          </div>
          <form onSubmit={activar}>
            <div className="mb-3">
              <label className="form-label" htmlFor="clave">Crea tu contraseña</label>
              <input id="clave" type="password" className="form-control" autoComplete="new-password" required minLength={8}
                     value={clave} onChange={(e) => setClave(e.target.value)} />
              <small className="text-secondary">Mínimo 8 caracteres. Solo tú la vas a conocer.</small>
            </div>
            <div className="mb-3">
              <label className="form-label" htmlFor="confirmacion">Repítela</label>
              <input id="confirmacion" type="password" className="form-control" autoComplete="new-password" required minLength={8}
                     value={confirmacion} onChange={(e) => setConfirmacion(e.target.value)} />
            </div>
            {invitacion.requiereApoderado && <CamposApoderado valor={apoderado} alCambiar={setApoderado} />}
            <div className="form-check mb-3">
              <input id="aceptaPrivacidad" type="checkbox" className="form-check-input" required
                     checked={aceptaPrivacidad} onChange={(e) => setAceptaPrivacidad(e.target.checked)} />
              <label className="form-check-label small" htmlFor="aceptaPrivacidad">
                Acepto el tratamiento de mis datos según la{' '}
                <Link to="/privacidad" target="_blank" rel="noopener">política de privacidad</Link>.
              </label>
            </div>
            <button className="btn btn-primary w-100" type="submit" disabled={enviando}>
              {enviando ? 'Activando…' : 'Activar mi cuenta'}
            </button>
          </form>
        </>
      )}
      <div className="text-center mt-3"><Link to="/ingreso" className="small">← Ir al inicio de sesión</Link></div>
    </MarcoAcceso>
  )
}

import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../../servicios/api.js'
import Mensaje from '../../componentes/Mensaje.jsx'
import CamposApoderado from '../../componentes/CamposApoderado.jsx'

const SIN_APODERADO = { apoderado: '', autorizaApoderado: false }

/** Para entrar a otro concurso con su código sin crear otra cuenta. */
export default function AgregarCodigo() {
  const navegar = useNavigate()
  const [codigo, setCodigo] = useState('')
  const [invitacion, setInvitacion] = useState(null)
  const [apoderado, setApoderado] = useState(SIN_APODERADO)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)

  // Paso 1: reviso el código y muestro a qué concurso entraría
  async function revisar(evento) {
    evento.preventDefault()
    setError('')
    try {
      setInvitacion(await api.obtener(`/autenticacion/invitacion/${encodeURIComponent(codigo.trim())}`))
    } catch (fallo) {
      setError(fallo.message)
    }
  }

  // Paso 2: confirma y lo llevo de frente a inscribir su proyecto en ese concurso
  async function unirme(evento) {
    evento.preventDefault()
    setError('')
    setEnviando(true)
    try {
      const concurso = await api.enviar('/participante/codigo', { codigo: invitacion.codigo, ...apoderado })
      navegar(`/participante/registro?concursoId=${concurso.id}`)
    } catch (fallo) {
      setError(fallo.message)
    } finally {
      setEnviando(false)
    }
  }

  function cancelar() {
    setInvitacion(null)
    setApoderado(SIN_APODERADO)
    setError('')
  }

  return (
    <section className="card mb-4"><div className="card-body">
      <h2 className="h6">¿Te pasaron el código de otro concurso?</h2>
      <Mensaje texto={error} />
      {!invitacion ? (
        <form className="d-flex gap-2" onSubmit={revisar}>
          <input className="form-control text-uppercase codigo-invitacion" placeholder="XXXX-XXXX" aria-label="Código del concurso"
                 autoComplete="off" required maxLength={20} value={codigo} onChange={(e) => setCodigo(e.target.value)} />
          <button className="btn btn-suave text-nowrap" type="submit">Revisar código</button>
        </form>
      ) : (
        <form onSubmit={unirme}>
          <p className="mb-2">Vas a inscribirte a <strong>{invitacion.concurso}</strong> con tu misma cuenta.</p>
          {invitacion.requiereApoderado && <CamposApoderado valor={apoderado} alCambiar={setApoderado} />}
          <div className="d-flex gap-2">
            <button className="btn btn-primary" type="submit" disabled={enviando}>{enviando ? 'Inscribiendo…' : 'Inscribirme'}</button>
            <button className="btn btn-outline-secondary" type="button" onClick={cancelar}>Cancelar</button>
          </div>
        </form>
      )}
    </div></section>
  )
}

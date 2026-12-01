import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api } from '../../servicios/api.js'
import Mensaje from '../../componentes/Mensaje.jsx'
import MarcoAcceso from './MarcoAcceso.jsx'

/** Pantalla a la que lleva el enlace del correo: confirma la cuenta y manda a iniciar sesión. */
export default function ConfirmarCorreo() {
  const [parametros] = useSearchParams()
  const token = parametros.get('token') ?? ''
  const [resultado, setResultado] = useState(null)
  const [error, setError] = useState('')
  // En desarrollo React monta dos veces; el enlace solo sirve una vez, así que lo envío una sola vez
  const enviado = useRef(false)

  useEffect(() => {
    if (enviado.current) return
    enviado.current = true
    api.enviar('/autenticacion/confirmar-correo', { token })
      .then(setResultado)
      .catch((fallo) => setError(fallo.message))
  }, [token])

  const destino = resultado
    ? `/ingreso?confirmado&correo=${encodeURIComponent(resultado.correo)}${resultado.concursoId ? `&concurso=${resultado.concursoId}` : ''}`
    : '/ingreso'

  return (
    <MarcoAcceso>
      <span className="etiqueta-seccion">Confirmar correo</span>
      <h1 className="h2">Activar mi cuenta</h1>
      {!resultado && !error && <p className="text-secondary">Confirmando…</p>}
      <Mensaje texto={error} />
      {resultado && <Mensaje tipo="exito" texto={resultado.mensaje} />}
      <Link className="btn btn-primary w-100" to={destino}>Ir a iniciar sesión</Link>
    </MarcoAcceso>
  )
}

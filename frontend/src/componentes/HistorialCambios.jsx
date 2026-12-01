import { useState } from 'react'
import { api } from '../servicios/api.js'
import Mensaje from './Mensaje.jsx'
import { formatearFechaHora } from '../utilidades/formato.js'

/**
 * Historial de cambios (quién hizo qué y cuándo). Viene cerrado y se descarga recién al abrirlo,
 * para no cargar la página con algo que casi siempre se consulta solo ante un reclamo.
 */
export default function HistorialCambios({ ruta, titulo = 'Historial de cambios' }) {
  const [registros, setRegistros] = useState(null)
  const [error, setError] = useState('')

  async function alAbrir(evento) {
    if (!evento.currentTarget.open || registros) return
    try {
      setRegistros(await api.obtener(ruta))
    } catch (fallo) {
      setError(fallo.message)
    }
  }

  return (
    <details className="card mb-3" onToggle={alAbrir}>
      <summary className="card-body h6 mb-0" style={{ cursor: 'pointer' }}>
        {titulo} <small className="text-secondary fw-normal">· quién cambió qué y cuándo</small>
      </summary>
      <div className="card-body pt-0">
        <Mensaje texto={error} />
        {!registros && !error && <p className="text-secondary small mb-0">Cargando…</p>}
        {registros?.length === 0 && <p className="text-secondary small mb-0">Todavía no hay cambios registrados.</p>}
        {registros?.length > 0 && (
          <div className="table-responsive">
            <table className="table table-sm align-middle mb-0">
              <thead><tr><th>Fecha</th><th>Quién</th><th>Acción</th><th>Detalle</th></tr></thead>
              <tbody>
                {registros.map((r, i) => (
                  <tr key={i}>
                    <td className="small text-nowrap">{formatearFechaHora(r.momento)}</td>
                    <td className="small">{r.usuario}<span className="d-block text-secondary">{r.correo}</span></td>
                    <td className="small fw-semibold">{r.accion}</td>
                    <td className="small">{r.detalle ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </details>
  )
}

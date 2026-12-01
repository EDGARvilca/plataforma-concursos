import { useState } from 'react'
import { api } from '../servicios/api.js'
import Mensaje from './Mensaje.jsx'

/**
 * Invitar a muchos de una vez desde Excel o CSV. Lo usan el administrador (jurados y organizadores)
 * y el organizador (participantes de su concurso): se baja la plantilla, se llena y se sube.
 * Cada fila válida recibe su correo; las que tienen problemas se muestran con su número de fila.
 */
export default function ImportarLista({ titulo, descripcion, rutaImportar, rutaPlantilla, nombrePlantilla, alTerminar }) {
  const [resultado, setResultado] = useState(null)
  const [error, setError] = useState('')
  const [subiendo, setSubiendo] = useState(false)

  async function subir(evento) {
    evento.preventDefault()
    setError('')
    setResultado(null)
    const formulario = new FormData()
    formulario.append('archivo', evento.target.archivo.files[0])
    setSubiendo(true)
    try {
      setResultado(await api.subir(rutaImportar, formulario))
      evento.target.reset()
      alTerminar?.()
    } catch (fallo) {
      setError(fallo.message)
    } finally {
      setSubiendo(false)
    }
  }

  return (
    <div>
      {titulo && <h3 className="h6">{titulo}</h3>}
      <p className="small text-secondary">{descripcion}</p>
      <button type="button" className="btn btn-sm btn-outline-secondary mb-3"
              onClick={() => api.descargar(rutaPlantilla, nombrePlantilla).catch((f) => setError(f.message))}>
        Descargar plantilla
      </button>
      <form onSubmit={subir}>
        <input type="file" name="archivo" className="form-control mb-2" accept=".xlsx,.xls,.csv" required aria-label="Archivo con la lista" />
        <button className="btn btn-primary w-100" type="submit" disabled={subiendo}>
          {subiendo ? 'Invitando…' : 'Importar e invitar'}
        </button>
      </form>
      <div className="mt-3">
        <Mensaje texto={error} />
        {resultado && (
          <>
            <div className="alert alert-success py-2 small mb-2">
              {resultado.invitados} persona(s) invitada(s). A quien no tenía cuenta le llegará un correo para crear su contraseña.
            </div>
            {resultado.errores.length > 0 && (
              <div className="alert alert-warning py-2 small mb-0">
                <strong>{resultado.errores.length} fila(s) no se importaron:</strong>
                <ul className="mb-0 ps-3">
                  {resultado.errores.map((e) => (
                    <li key={e.fila}>Fila {e.fila}{e.correo ? ` (${e.correo})` : ''}: {e.motivo}</li>
                  ))}
                </ul>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  )
}

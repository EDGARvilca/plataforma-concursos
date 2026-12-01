import { useState } from 'react'

/**
 * Para listas largas (cientos de inscritos o usuarios): dibujo de a poco y agrego más con un botón.
 * Así la pantalla no se pone pesada en celulares sencillos. Los filtros y la búsqueda siguen sobre la lista completa.
 */
export function useMostrarMas(lista, paso = 50) {
  const [limite, setLimite] = useState(paso)
  const visibles = lista.length > limite ? lista.slice(0, limite) : lista
  const restantes = lista.length - visibles.length

  const boton = restantes > 0 ? (
    <div className="text-center mt-3">
      <button type="button" className="btn btn-outline-secondary btn-sm" onClick={() => setLimite(limite + paso)}>
        Mostrar {Math.min(paso, restantes)} más <span className="text-secondary">({restantes} restantes)</span>
      </button>
    </div>
  ) : null

  return { visibles, boton }
}

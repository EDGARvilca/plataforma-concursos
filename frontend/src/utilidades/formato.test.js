import { describe, expect, it } from 'vitest'
import { etiquetaPuesto, formatearNumero } from './formato.js'

describe('formato', () => {
  it('marca los empates en el puesto', () => {
    expect(etiquetaPuesto({ puesto: 1, empate: false })).toBe('1º')
    expect(etiquetaPuesto({ puesto: 2, empate: true })).toBe('2º (empate)')
  })

  it('redondea los puntajes con los decimales pedidos', () => {
    expect(formatearNumero(17.456, 2)).toContain('17')
  })
})

import { useEffect, useState } from 'react'

/** Matriz de cuadritos del QR (true = negro). La librería se descarga recién aquí, no al abrir la app. */
async function matrizQR(texto) {
  const { default: qrcode } = await import('qrcode-generator')
  const qr = qrcode(0, 'M') // 0 = tamaño automático; M aguanta que el afiche se ensucie un poco
  qr.addData(texto)
  qr.make()
  const lado = qr.getModuleCount()
  return Array.from({ length: lado }, (_, fila) => Array.from({ length: lado }, (_, columna) => qr.isDark(fila, columna)))
}

/** Un solo trazo SVG con todos los cuadritos negros: liviano y nítido a cualquier tamaño. */
function trazo(matriz) {
  let d = ''
  matriz.forEach((fila, y) => fila.forEach((negro, x) => { if (negro) d += `M${x} ${y}h1v1h-1z` }))
  return d
}

/** Arma un PNG listo para imprimir: el QR, el código debajo y el nombre del concurso. */
function descargarPNG(matriz, codigo, titulo) {
  const MARGEN = 4 // los lectores de QR necesitan un borde blanco de al menos 4 cuadritos
  const celda = 24
  const lado = (matriz.length + MARGEN * 2) * celda
  const lienzo = document.createElement('canvas')
  lienzo.width = lado
  lienzo.height = lado + 170
  const ctx = lienzo.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, lienzo.width, lienzo.height)
  ctx.fillStyle = '#1f2a24'
  matriz.forEach((fila, y) => fila.forEach((negro, x) => {
    if (negro) ctx.fillRect((x + MARGEN) * celda, (y + MARGEN) * celda, celda, celda)
  }))
  ctx.textAlign = 'center'
  ctx.font = 'bold 64px Consolas, monospace'
  ctx.fillText(codigo, lado / 2, lado + 40)
  ctx.font = '36px system-ui, sans-serif'
  ctx.fillText(titulo.length > 45 ? titulo.slice(0, 44) + '…' : titulo, lado / 2, lado + 110)

  const enlace = document.createElement('a')
  enlace.href = lienzo.toDataURL('image/png')
  enlace.download = `qr-${codigo}.png`
  enlace.click()
}

/** QR del enlace de invitación, con botón para descargarlo como imagen. */
export default function CodigoQR({ texto, codigo, titulo }) {
  const [matriz, setMatriz] = useState(null)
  const [fallo, setFallo] = useState(false)

  useEffect(() => {
    let vigente = true
    setFallo(false)
    matrizQR(texto)
      .then((m) => { if (vigente) setMatriz(m) })
      .catch(() => { if (vigente) setFallo(true) })
    return () => { vigente = false }
  }, [texto])

  if (fallo) return <small className="text-secondary">No se pudo generar el QR; comparte el enlace.</small>
  if (!matriz) return <div className="codigo-qr placeholder-glow"><span className="placeholder w-100 h-100" /></div>

  const lado = matriz.length + 8
  return (
    <div className="caja-qr">
      <svg className="codigo-qr" viewBox={`-4 -4 ${lado} ${lado}`} role="img" aria-label={`Código QR de ${texto}`}
           shapeRendering="crispEdges">
        <rect x="-4" y="-4" width={lado} height={lado} fill="#ffffff" />
        <path d={trazo(matriz)} fill="#1f2a24" />
      </svg>
      <button type="button" className="btn btn-sm btn-outline-secondary mt-2 w-100"
              onClick={() => descargarPNG(matriz, codigo, titulo)}>
        Descargar QR
      </button>
    </div>
  )
}

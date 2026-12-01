/**
 * En la versión sin servidor (GitHub Pages) no salen correos: muestro el enlace que le llegaría
 * a la persona invitada, para poder probar la activación. Con servidor esto nunca aparece.
 */
export default function AvisoEnlaceDemo({ enlace }) {
  if (!enlace) return null
  return (
    <div className="alert alert-info small">
      En esta versión de prueba no se envían correos. Este es el enlace que le llegaría:{' '}
      <a href={enlace}>{enlace}</a>
    </div>
  )
}

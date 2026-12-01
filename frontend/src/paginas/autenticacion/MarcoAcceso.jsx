import Logo from '../../componentes/Logo.jsx'
import PanelHistoria from './PanelHistoria.jsx'

/**
 * Marco de todas las pantallas de acceso (ingresar, unirse, activar, recuperar clave...):
 * panel verde con la historia a la izquierda y la tarjeta a la derecha. En el celular el panel verde
 * no se muestra, así que pongo el logo arriba de la tarjeta para no perder la marca.
 */
export default function MarcoAcceso({ children }) {
  return (
    <div className="container-fluid pagina-acceso">
      <div className="row min-vh-100">
        <PanelHistoria />
        <section className="col-lg-5 d-flex align-items-center justify-content-center p-3">
          <div className="card tarjeta-acceso w-100">
            <div className="card-body p-4 p-md-5">
              <div className="d-lg-none text-center mb-4"><Logo tamano={56} /></div>
              {children}
            </div>
          </div>
        </section>
      </div>
    </div>
  )
}

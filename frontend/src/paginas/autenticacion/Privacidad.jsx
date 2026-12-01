import { Link } from 'react-router-dom'

/**
 * Política de privacidad (texto base). Antes del lanzamiento la debe revisar un asesor legal.
 * Falta completar el correo de contacto del responsable.
 */
export default function Privacidad() {
  return (
    <div className="container py-4 py-md-5" style={{ maxWidth: 760 }}>
      <Link to="/ingreso" className="small">← Volver</Link>
      <h1 className="h2 mt-3">Política de privacidad</h1>
      <p className="text-secondary small">Evalúa Concursos · Ley N.º 29733, Ley de Protección de Datos Personales, y su reglamento.</p>

      <h2 className="h5 mt-4">¿Quién es responsable de tus datos?</h2>
      <p>
        El responsable del tratamiento es <strong>Evalúa Concursos</strong>, con RUC <strong>10746979156</strong>, titular
        de esta plataforma; y, para cada concurso, la institución que lo organiza. Para cualquier consulta puedes escribir
        al correo de contacto indicado por el organizador.
      </p>

      <h2 className="h5 mt-4">¿Qué datos guardamos?</h2>
      <ul>
        <li>Tu nombre completo, correo electrónico y contraseña (guardada de forma cifrada, nadie puede leerla).</li>
        <li>Los proyectos que inscribes: título, resumen, integrantes, institución o grado y el archivo que subes.</li>
        <li>Si el concurso es para menores de edad, el nombre del padre, madre o apoderado que autoriza la participación.</li>
        <li>La fecha en que aceptaste esta política y en que te inscribiste en cada concurso.</li>
      </ul>

      <h2 className="h5 mt-4">¿Para qué los usamos?</h2>
      <ul>
        <li>Crear y proteger tu cuenta, y enviarte los correos necesarios (confirmación y recuperación de contraseña).</li>
        <li>Gestionar tu inscripción: que el organizador y los jurados asignados puedan revisar y calificar tu proyecto.</li>
        <li>Publicar los resultados del concurso (título del proyecto, integrantes, puesto y puntaje).</li>
      </ul>
      <p>No vendemos ni compartimos tus datos con terceros para publicidad.</p>

      <h2 className="h5 mt-4">¿Quién puede verlos?</h2>
      <p>
        El organizador del concurso, los jurados que evalúan tu proyecto y el administrador de la plataforma.
        Los jurados solo ven los proyectos que les asignaron.
      </p>

      <h2 className="h5 mt-4">¿Por cuánto tiempo?</h2>
      <p>
        Mientras tu cuenta esté activa y el tiempo necesario para la constancia de los resultados del concurso.
        Si te registras y no confirmas tu correo en 48 horas, tu cuenta se borra automáticamente.
      </p>

      <h2 className="h5 mt-4">Tus derechos</h2>
      <p>
        Puedes pedir acceder, corregir, cancelar u oponerte al uso de tus datos (derechos ARCO) escribiendo al organizador
        del concurso o al administrador de la plataforma. Si no recibes respuesta, puedes acudir a la Autoridad Nacional
        de Protección de Datos Personales del Ministerio de Justicia y Derechos Humanos.
      </p>

      <h2 className="h5 mt-4">Menores de edad</h2>
      <p>
        Cuando un concurso está dirigido a menores, pedimos el nombre y la autorización de su padre, madre o apoderado
        antes de completar la inscripción.
      </p>
    </div>
  )
}

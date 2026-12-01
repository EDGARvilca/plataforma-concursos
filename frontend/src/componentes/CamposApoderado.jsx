/**
 * Autorización del padre, madre o apoderado, para concursos con participantes menores de edad.
 * La uso al registrarse y al agregar el código de otro concurso.
 */
export default function CamposApoderado({ valor, alCambiar }) {
  return (
    <fieldset className="recuadro mb-3">
      <legend className="h6 mb-2">Autorización del padre, madre o apoderado</legend>
      <p className="small text-secondary mb-2">
        Este concurso es para menores de edad, así que necesitamos que un adulto responsable autorice tu inscripción.
      </p>
      <label className="form-label small" htmlFor="apoderado">Nombre completo del padre, madre o apoderado</label>
      <input id="apoderado" className="form-control mb-2" required minLength={3} maxLength={120}
             value={valor.apoderado} onChange={(e) => alCambiar({ ...valor, apoderado: e.target.value })} />
      <div className="form-check">
        <input id="autorizaApoderado" type="checkbox" className="form-check-input" required
               checked={valor.autorizaApoderado} onChange={(e) => alCambiar({ ...valor, autorizaApoderado: e.target.checked })} />
        <label className="form-check-label small" htmlFor="autorizaApoderado">
          Mi padre, madre o apoderado conoce y autoriza mi participación y el uso de mis datos para este concurso.
        </label>
      </div>
    </fieldset>
  )
}

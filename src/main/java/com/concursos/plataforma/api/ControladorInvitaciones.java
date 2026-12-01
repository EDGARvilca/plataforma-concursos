package com.concursos.plataforma.api;

import com.concursos.plataforma.model.AccesoConcurso;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.InvitacionConcurso;
import com.concursos.plataforma.service.CompetitionService;
import com.concursos.plataforma.service.CurrentUserService;
import com.concursos.plataforma.service.ServicioAuditoria;
import com.concursos.plataforma.service.ServicioCuentasInvitadas;
import java.io.IOException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import com.concursos.plataforma.service.ServicioInvitaciones;
import com.concursos.plataforma.service.ServicioInvitaciones.Condiciones;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Código de invitación de un concurso, visto por el organizador: generarlo, cambiar sus condiciones,
 * desactivarlo, ver quién entró con él y retirar a quien se coló.
 * La ruta cae dentro de /api/concursos/**, así que solo entran administradores y organizadores.
 */
@RestController
@RequestMapping("/api/concursos/{id}/invitacion")
public class ControladorInvitaciones {

    public record InvitacionVista(Long id, String codigo, LocalDate venceEn, Integer maximoUsos, int usos,
                                  String dominio, boolean requiereApoderado, boolean disponible, String motivo,
                                  LocalDateTime creadaEn) {
    }

    /** invitacionId es nulo si el organizador lo invitó directamente (correo o Excel). */
    public record InscritoVista(Long id, String nombre, String correo, boolean activo, boolean correoVerificado,
                                boolean invitacionPendiente, LocalDateTime registradoEn, Long invitacionId,
                                boolean retirado, boolean tieneProyecto, String apoderado) {
    }

    public record SolicitudParticipante(String nombre, String correo) {
    }

    public record DatosInvitacion(InvitacionVista invitacion, List<InscritoVista> registrados) {
    }

    public record SolicitudInvitacion(LocalDate venceEn, Integer maximoUsos, String dominio, Boolean requiereApoderado) {
        Condiciones condiciones() {
            return new Condiciones(venceEn, maximoUsos, dominio, Boolean.TRUE.equals(requiereApoderado));
        }
    }

    public record SolicitudRetiro(Boolean retirarProyecto) {
    }

    private final CompetitionService concursos;
    private final ServicioInvitaciones invitaciones;
    private final CurrentUserService usuarioActual;
    private final Clock reloj;
    private final ServicioAuditoria auditoria;

    public ControladorInvitaciones(CompetitionService concursos, ServicioInvitaciones invitaciones,
                                   CurrentUserService usuarioActual, Clock reloj, ServicioAuditoria auditoria) {
        this.auditoria = auditoria;
        this.concursos = concursos;
        this.invitaciones = invitaciones;
        this.usuarioActual = usuarioActual;
        this.reloj = reloj;
    }

    @GetMapping
    public DatosInvitacion ver(@PathVariable Long id, Authentication autenticacion) {
        return datos(gestionable(id, autenticacion));
    }

    /** Genera un código nuevo; si ya había uno, ese deja de servir. */
    @PostMapping
    public DatosInvitacion generar(@PathVariable Long id, @RequestBody SolicitudInvitacion solicitud,
                                   Authentication autenticacion) {
        AppUser usuario = usuarioActual.require(autenticacion);
        Competition concurso = concursos.getManageable(id, usuario);
        InvitacionConcurso nueva = invitaciones.generar(concurso, solicitud.condiciones(), usuario);
        auditoria.registrar(usuario, id, "Código de invitación generado", nueva.getCodigo() + " · " + condiciones(nueva));
        return datos(concurso);
    }

    /** Cambia cupo, fecha, dominio o autorización conservando el mismo código. */
    @PutMapping("/condiciones")
    public DatosInvitacion editarCondiciones(@PathVariable Long id, @RequestBody SolicitudInvitacion solicitud,
                                             Authentication autenticacion) {
        AppUser usuario = usuarioActual.require(autenticacion);
        Competition concurso = concursos.getManageable(id, usuario);
        InvitacionConcurso editada = invitaciones.editarCondiciones(concurso, solicitud.condiciones());
        auditoria.registrar(usuario, id, "Condiciones del código editadas", editada.getCodigo() + " · " + condiciones(editada));
        return datos(concurso);
    }

    @PutMapping("/desactivar")
    public DatosInvitacion desactivar(@PathVariable Long id, Authentication autenticacion) {
        AppUser usuario = usuarioActual.require(autenticacion);
        Competition concurso = concursos.getManageable(id, usuario);
        invitaciones.desactivar(concurso);
        auditoria.registrar(usuario, id, "Código de invitación desactivado", null);
        return datos(concurso);
    }

    @PutMapping("/registrados/{usuarioId}/retirar")
    public DatosInvitacion retirar(@PathVariable Long id, @PathVariable Long usuarioId,
                                   @RequestBody(required = false) SolicitudRetiro solicitud, Authentication autenticacion) {
        AppUser usuario = usuarioActual.require(autenticacion);
        Competition concurso = concursos.getManageable(id, usuario);
        boolean conProyecto = solicitud != null && Boolean.TRUE.equals(solicitud.retirarProyecto());
        AppUser retirado = invitaciones.retirar(concurso, usuarioId, conProyecto);
        auditoria.registrar(usuario, id, conProyecto ? "Participante y proyecto retirados" : "Participante retirado",
                retirado.getFullName() + " · " + retirado.getEmail());
        return datos(concurso);
    }

    // ---------------- Invitar participantes por correo o Excel ----------------

    @PostMapping("/participantes")
    public DatosInvitacion invitarParticipante(@PathVariable Long id, @RequestBody SolicitudParticipante solicitud,
                                               Authentication autenticacion) {
        AppUser organizador = usuarioActual.require(autenticacion);
        Competition concurso = concursos.getManageable(id, organizador);
        AppUser invitado = invitaciones.invitarParticipante(concurso, solicitud.nombre(), solicitud.correo(), organizador);
        auditoria.registrar(organizador, id, "Participante invitado", invitado.getFullName() + " · " + invitado.getEmail());
        return datos(concurso);
    }

    @PostMapping("/participantes/importar")
    public ServicioCuentasInvitadas.ResultadoImportacion importarParticipantes(@PathVariable Long id,
                                                                              @RequestParam("archivo") MultipartFile archivo,
                                                                              Authentication autenticacion) {
        AppUser organizador = usuarioActual.require(autenticacion);
        Competition concurso = concursos.getManageable(id, organizador);
        var resultado = invitaciones.importarParticipantes(concurso, archivo, organizador);
        if (resultado.invitados() > 0) {
            auditoria.registrar(organizador, id, "Participantes importados", resultado.invitados() + " desde "
                    + archivo.getOriginalFilename() + (resultado.errores().isEmpty() ? "" : " · " + resultado.errores().size() + " fila(s) con error"));
        }
        return resultado;
    }

    @GetMapping("/participantes/plantilla")
    public ResponseEntity<byte[]> plantillaParticipantes(@PathVariable Long id, Authentication autenticacion) throws IOException {
        gestionable(id, autenticacion);
        return Descargas.excel(invitaciones.plantillaParticipantes(), "plantilla-participantes.xlsx");
    }

    @PostMapping("/registrados/{usuarioId}/reenviar")
    public DatosInvitacion reenviar(@PathVariable Long id, @PathVariable Long usuarioId, Authentication autenticacion) {
        AppUser organizador = usuarioActual.require(autenticacion);
        Competition concurso = concursos.getManageable(id, organizador);
        AppUser invitado = invitaciones.reenviarInvitacion(concurso, usuarioId, organizador);
        auditoria.registrar(organizador, id, "Invitación reenviada", invitado.getEmail());
        return datos(concurso);
    }

    private static String condiciones(InvitacionConcurso i) {
        return "vence: " + (i.getVenceEn() == null ? "sin fecha" : i.getVenceEn())
                + " · tope: " + (i.getMaximoUsos() == null ? "sin tope" : i.getMaximoUsos())
                + " · dominio: " + (i.getDominioPermitido() == null ? "cualquiera" : i.getDominioPermitido())
                + (i.isRequiereApoderado() ? " · con apoderado" : "");
    }

    private Competition gestionable(Long id, Authentication autenticacion) {
        return concursos.getManageable(id, usuarioActual.require(autenticacion));
    }

    private DatosInvitacion datos(Competition concurso) {
        InvitacionVista vista = invitaciones.activa(concurso).map(this::vista).orElse(null);
        Set<Long> conProyecto = invitaciones.conProyecto(concurso);
        List<InscritoVista> inscritos = invitaciones.inscritos(concurso).stream()
                .map(acceso -> inscrito(acceso, conProyecto)).toList();
        return new DatosInvitacion(vista, inscritos);
    }

    private InscritoVista inscrito(AccesoConcurso acceso, Set<Long> conProyecto) {
        AppUser u = acceso.getUsuario();
        return new InscritoVista(u.getId(), u.getFullName(), u.getEmail(), u.isActive(), u.isCorreoVerificado(),
                u.isInvitacionPendiente(), acceso.getUnidoEn(),
                acceso.getInvitacion() == null ? null : acceso.getInvitacion().getId(), acceso.isRetirado(),
                conProyecto.contains(u.getId()), acceso.getApoderado());
    }

    private InvitacionVista vista(InvitacionConcurso invitacion) {
        String motivo = invitacion.motivoNoDisponible(LocalDate.now(reloj)).orElse(null);
        return new InvitacionVista(invitacion.getId(), invitacion.getCodigo(), invitacion.getVenceEn(),
                invitacion.getMaximoUsos(), invitacion.getUsos(), invitacion.getDominioPermitido(),
                invitacion.isRequiereApoderado(), motivo == null, motivo, invitacion.getCreadaEn());
    }
}

package com.concursos.plataforma.api;

import com.concursos.plataforma.api.Vistas.InstitucionVista;
import com.concursos.plataforma.api.Vistas.UsuarioVista;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.service.AdminService;
import com.concursos.plataforma.service.CurrentUserService;
import com.concursos.plataforma.service.ServicioAuditoria;
import com.concursos.plataforma.service.ServicioCuentasInvitadas;
import com.concursos.plataforma.service.ServicioCuentasInvitadas.ResultadoImportacion;
import java.io.IOException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gestión de usuarios e instituciones (solo administrador). */
@RestController
@RequestMapping("/api/administracion")
public class ControladorAdministracion {

    public record SolicitudUsuario(String nombre, String correo, String clave, Role rol, Long institucionId,
                                   boolean activo) {
    }

    /** Invitar por correo a jurados, organizadores o administradores: la contraseña la crea la propia persona. */
    public record SolicitudInvitacionPersonal(String nombre, String correo, Role rol, Long institucionId) {
    }

    public record SolicitudInstitucion(String nombre, String ciudad, boolean activa) {
    }

    private final AdminService administracion;
    private final ServicioAuditoria auditoria;
    private final CurrentUserService usuarioActual;
    private final ServicioCuentasInvitadas cuentasInvitadas;

    public ControladorAdministracion(AdminService administracion, ServicioAuditoria auditoria,
                                     CurrentUserService usuarioActual, ServicioCuentasInvitadas cuentasInvitadas) {
        this.cuentasInvitadas = cuentasInvitadas;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
        this.administracion = administracion;
    }

    @GetMapping("/usuarios")
    public List<UsuarioVista> usuarios() {
        return administracion.users().stream().map(Vistas::usuario).toList();
    }

    @PostMapping("/usuarios")
    public UsuarioVista crearUsuario(@RequestBody SolicitudUsuario solicitud, Authentication autenticacion) {
        var creado = administracion.create(solicitud.nombre(), solicitud.correo(), solicitud.clave(),
                solicitud.rol(), solicitud.institucionId(), solicitud.activo());
        auditoria.registrar(usuarioActual.require(autenticacion), null, "Usuario creado",
                creado.getEmail() + " · " + creado.getRole().getLabel());
        return Vistas.usuario(creado);
    }

    @PutMapping("/usuarios/{id}")
    public UsuarioVista actualizarUsuario(@PathVariable Long id, @RequestBody SolicitudUsuario solicitud,
                                          Authentication autenticacion) {
        var editado = administracion.update(id, solicitud.nombre(), solicitud.correo(), solicitud.rol(),
                solicitud.clave(), autenticacion.getName(), solicitud.institucionId(), solicitud.activo());
        boolean cambioClave = solicitud.clave() != null && !solicitud.clave().isBlank();
        auditoria.registrar(usuarioActual.require(autenticacion), null, "Usuario editado",
                editado.getEmail() + " · " + editado.getRole().getLabel() + (editado.isActive() ? "" : " · desactivado")
                        + (cambioClave ? " · contraseña cambiada" : ""));
        return Vistas.usuario(editado);
    }

    @GetMapping("/instituciones")
    public List<InstitucionVista> instituciones() {
        return administracion.institutions().stream().map(Vistas::institucion).toList();
    }

    @PostMapping("/instituciones")
    public InstitucionVista crearInstitucion(@RequestBody SolicitudInstitucion solicitud) {
        return Vistas.institucion(administracion.saveInstitution(null, solicitud.nombre(), solicitud.ciudad(), solicitud.activa()));
    }

    @PutMapping("/instituciones/{id}")
    public InstitucionVista actualizarInstitucion(@PathVariable Long id, @RequestBody SolicitudInstitucion solicitud) {
        return Vistas.institucion(administracion.saveInstitution(id, solicitud.nombre(), solicitud.ciudad(), solicitud.activa()));
    }

    // ---------------- Invitaciones por correo ----------------

    @PostMapping("/usuarios/invitar")
    public UsuarioVista invitar(@RequestBody SolicitudInvitacionPersonal solicitud, Authentication autenticacion) {
        var admin = usuarioActual.require(autenticacion);
        var invitado = cuentasInvitadas.invitarPersonal(solicitud.nombre(), solicitud.correo(), solicitud.rol(), solicitud.institucionId(), admin);
        auditoria.registrar(admin, null, "Usuario invitado", invitado.getEmail() + " · " + invitado.getRole().getLabel());
        return Vistas.usuario(invitado);
    }

    @PostMapping("/usuarios/{id}/reenviar-invitacion")
    public UsuarioVista reenviarInvitacion(@PathVariable Long id, Authentication autenticacion) {
        var admin = usuarioActual.require(autenticacion);
        var invitado = administracion.user(id);
        cuentasInvitadas.enviarInvitacion(invitado, admin, null);
        auditoria.registrar(admin, null, "Invitación reenviada", invitado.getEmail());
        return Vistas.usuario(invitado);
    }

    /** Importa una lista (Excel o CSV) e invita a cada persona. Devuelve cuántos se invitaron y qué filas fallaron. */
    @PostMapping("/usuarios/importar")
    public ResultadoImportacion importar(@RequestParam("archivo") MultipartFile archivo, Authentication autenticacion) {
        var admin = usuarioActual.require(autenticacion);
        ResultadoImportacion resultado = cuentasInvitadas.importarPersonal(archivo, admin);
        if (resultado.invitados() > 0) {
            auditoria.registrar(admin, null, "Usuarios importados", resultado.invitados() + " invitado(s) desde "
                    + archivo.getOriginalFilename() + (resultado.errores().isEmpty() ? "" : " · " + resultado.errores().size() + " fila(s) con error"));
        }
        return resultado;
    }

    @GetMapping("/usuarios/plantilla")
    public ResponseEntity<byte[]> plantilla() throws IOException {
        return Descargas.excel(cuentasInvitadas.plantillaPersonal(), "plantilla-usuarios.xlsx");
    }

    /** Últimas 200 acciones de toda la plataforma, para el administrador. */
    @GetMapping("/historial")
    public List<ControladorConcursos.RegistroVista> historial() {
        return auditoria.recientes().stream().map(ControladorConcursos.RegistroVista::de).toList();
    }
}

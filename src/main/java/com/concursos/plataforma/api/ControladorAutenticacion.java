package com.concursos.plataforma.api;

import com.concursos.plataforma.api.Vistas.UsuarioVista;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.repository.AppUserRepository;
import com.concursos.plataforma.model.InvitacionConcurso;
import com.concursos.plataforma.service.LimitadorIntentos;
import com.concursos.plataforma.service.ServicioRecuperacionClave;
import com.concursos.plataforma.service.ServicioInvitaciones;
import com.concursos.plataforma.service.ServicioCuentasInvitadas;
import com.concursos.plataforma.service.ServicioVerificacionCorreo;
import java.time.Duration;
import java.time.LocalDate;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Inicio y cierre de sesión, recuperación de contraseña y registro de participantes con código de invitación.
 * Las rutas públicas tienen tope de intentos por IP para frenar a quien prueba claves o códigos al azar.
 */
@RestController
@RequestMapping("/api/autenticacion")
public class ControladorAutenticacion {

    public record SolicitudInicio(@NotBlank(message = "Escribe tu correo") String correo,
                                  @NotBlank(message = "Escribe tu contraseña") String clave) {
    }

    public record SolicitudOlvido(@NotBlank(message = "Escribe tu correo") String correo) {
    }

    public record SolicitudRestablecer(@NotBlank String token, String clave, String confirmacion) {
    }

    public record SolicitudUnirse(@NotBlank(message = "Escribe el código del concurso") String codigo,
                                  String nombre, String correo, String clave, String confirmacion,
                                  Boolean aceptaPrivacidad, String apoderado, Boolean autorizaApoderado) {
    }

    public record SolicitudToken(@NotBlank(message = "El enlace no es válido") String token) {
    }

    public record SolicitudActivacion(@NotBlank(message = "El enlace no es válido") String token, String clave,
                                      String confirmacion, Boolean aceptaPrivacidad, String apoderado,
                                      Boolean autorizaApoderado) {
    }

    /** Lo mínimo que ve alguien antes de registrarse: a qué concurso entra y qué correo se le pide. */
    public record InvitacionPublica(String codigo, String concurso, String descripcion, LocalDate fechaCierre,
                                    String dominio, boolean requiereApoderado) {
    }

    private static final Duration MINUTO = Duration.ofMinutes(1);
    private static final Duration CUARTO_DE_HORA = Duration.ofMinutes(15);

    private final AuthenticationManager gestorAutenticacion;
    private final AppUserRepository usuarios;
    private final ServicioRecuperacionClave recuperacion;
    private final ServicioInvitaciones invitaciones;
    private final ServicioVerificacionCorreo verificacion;
    private final LimitadorIntentos limitador;
    private final ServicioCuentasInvitadas cuentasInvitadas;

    /** En producción es false: no hay cuentas de prueba ni sus botones en el login. */
    @org.springframework.beans.factory.annotation.Value("${app.cuentas-demo:false}")
    private boolean cuentasDemo;
    private final SecurityContextRepository repositorioContexto = new HttpSessionSecurityContextRepository();
    private final SecurityContextHolderStrategy estrategiaContexto = SecurityContextHolder.getContextHolderStrategy();

    public ControladorAutenticacion(AuthenticationManager gestorAutenticacion, AppUserRepository usuarios,
                                    ServicioRecuperacionClave recuperacion, ServicioInvitaciones invitaciones,
                                    ServicioVerificacionCorreo verificacion,
                                    LimitadorIntentos limitador, ServicioCuentasInvitadas cuentasInvitadas) {
        this.cuentasInvitadas = cuentasInvitadas;
        this.gestorAutenticacion = gestorAutenticacion;
        this.usuarios = usuarios;
        this.recuperacion = recuperacion;
        this.invitaciones = invitaciones;
        this.verificacion = verificacion;
        this.limitador = limitador;
    }

    @PostMapping("/iniciar")
    public UsuarioVista iniciarSesion(@RequestBody @jakarta.validation.Valid SolicitudInicio solicitud,
                                      HttpServletRequest peticion, HttpServletResponse respuesta) {
        String correo = solicitud.correo().trim().toLowerCase();
        // Un colegio entero puede salir por la misma IP, por eso el tope por IP es amplio y el de cada cuenta es estricto
        limitador.exigir("ingreso:" + peticion.getRemoteAddr(), 60, MINUTO);
        limitador.exigir("ingreso-cuenta:" + correo, 10, CUARTO_DE_HORA);
        Authentication autenticacion = gestorAutenticacion.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(correo, solicitud.clave()));

        // Reviso la confirmación recién después de validar la clave: así no se revela nada a quien no la sabe
        AppUser usuario = usuarios.findByEmail(correo).orElseThrow();
        if (!usuario.isCorreoVerificado()) {
            throw new LockedException("Correo sin confirmar");
        }

        // Cambio el id de la sesión para evitar que alguien la fije de antemano
        if (peticion.getSession(false) != null) {
            peticion.changeSessionId();
        }

        // Guardo la sesión para que el navegador siga autenticado en las siguientes llamadas
        SecurityContext contexto = estrategiaContexto.createEmptyContext();
        contexto.setAuthentication(autenticacion);
        estrategiaContexto.setContext(contexto);
        repositorioContexto.saveContext(contexto, peticion, respuesta);

        return Vistas.usuario(usuario);
    }

    /** Lo que el login necesita saber antes de entrar: si se muestran los botones de cuentas de prueba. */
    @GetMapping("/configuracion")
    public Map<String, Boolean> configuracion() {
        return Map.of("cuentasDemo", cuentasDemo);
    }

    @PostMapping("/salir")
    public Map<String, String> cerrarSesion(HttpServletRequest peticion, HttpServletResponse respuesta,
                                            Authentication autenticacion) {
        new SecurityContextLogoutHandler().logout(peticion, respuesta, autenticacion);
        return Map.of("mensaje", "Sesión cerrada");
    }

    /** Devuelve el usuario de la sesión actual; el frontend lo usa al cargar la página. */
    @GetMapping("/yo")
    public UsuarioVista usuarioActual(Authentication autenticacion) {
        AppUser usuario = usuarios.findByEmail(autenticacion.getName())
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        return Vistas.usuario(usuario);
    }

    /** Siempre responde igual para no revelar si el correo existe. El enlace sale solo por correo. */
    @PostMapping("/olvide")
    public Map<String, String> olvideContrasena(@RequestBody @jakarta.validation.Valid SolicitudOlvido solicitud,
                                                HttpServletRequest peticion) {
        limitador.exigir("olvide:" + peticion.getRemoteAddr(), 30, CUARTO_DE_HORA);
        limitador.exigir("olvide-cuenta:" + solicitud.correo().trim().toLowerCase(), 3, CUARTO_DE_HORA);
        recuperacion.solicitar(solicitud.correo());
        return Map.of("mensaje", "Si el correo está registrado, te llegará un enlace para crear una contraseña nueva.");
    }

    @GetMapping("/restablecer/validar")
    public Map<String, Boolean> validarToken(@org.springframework.web.bind.annotation.RequestParam String token) {
        recuperacion.validar(token);
        return Map.of("valido", true);
    }

    @PostMapping("/restablecer")
    public Map<String, String> restablecer(@RequestBody @jakarta.validation.Valid SolicitudRestablecer solicitud) {
        recuperacion.restablecer(solicitud.token(), solicitud.clave(), solicitud.confirmacion());
        return Map.of("mensaje", "Contraseña actualizada, ya puedes iniciar sesión");
    }

    // ---------------- Registro con código de invitación ----------------

    @GetMapping("/invitacion/{codigo}")
    public InvitacionPublica verInvitacion(@PathVariable String codigo, HttpServletRequest peticion) {
        limitador.exigir("invitacion:" + peticion.getRemoteAddr(), 120, MINUTO);
        InvitacionConcurso invitacion = invitaciones.consultar(codigo);
        var concurso = invitacion.getConcurso();
        return new InvitacionPublica(invitacion.getCodigo(), concurso.getName(), concurso.getDescription(),
                concurso.getEndDate(), invitacion.getDominioPermitido(), invitacion.isRequiereApoderado());
    }

    @PostMapping("/unirse")
    public Map<String, String> unirse(@RequestBody @jakarta.validation.Valid SolicitudUnirse solicitud,
                                      HttpServletRequest peticion) {
        limitador.exigir("unirse:" + peticion.getRemoteAddr(), 100, CUARTO_DE_HORA);
        AppUser usuario = invitaciones.registrar(new ServicioInvitaciones.DatosRegistro(solicitud.codigo(),
                solicitud.nombre(), solicitud.correo(), solicitud.clave(), solicitud.confirmacion(),
                Boolean.TRUE.equals(solicitud.aceptaPrivacidad()), solicitud.apoderado(),
                Boolean.TRUE.equals(solicitud.autorizaApoderado())));
        return Map.of("mensaje", "Te enviamos un correo para confirmar tu cuenta.", "correo", usuario.getEmail());
    }

    @PostMapping("/confirmar-correo")
    public Map<String, Object> confirmarCorreo(@RequestBody @jakarta.validation.Valid SolicitudToken solicitud,
                                               HttpServletRequest peticion) {
        limitador.exigir("confirmar:" + peticion.getRemoteAddr(), 20, CUARTO_DE_HORA);
        AppUser usuario = verificacion.confirmar(solicitud.token());
        // Lo llevo al concurso con el que creó su cuenta para que inscriba su proyecto de frente
        Long concursoId = usuario.getInvitacion() == null ? null : usuario.getInvitacion().getConcurso().getId();
        var respuesta = new java.util.HashMap<String, Object>();
        respuesta.put("mensaje", "Correo confirmado. Ya puedes iniciar sesión.");
        respuesta.put("correo", usuario.getEmail());
        respuesta.put("concursoId", concursoId);
        return respuesta;
    }

    @PostMapping("/reenviar-confirmacion")
    public Map<String, String> reenviarConfirmacion(@RequestBody @jakarta.validation.Valid SolicitudOlvido solicitud,
                                                    HttpServletRequest peticion) {
        limitador.exigir("reenviar:" + peticion.getRemoteAddr(), 30, CUARTO_DE_HORA);
        limitador.exigir("reenviar-cuenta:" + solicitud.correo().trim().toLowerCase(), 3, CUARTO_DE_HORA);
        verificacion.reenviar(solicitud.correo());
        return Map.of("mensaje", "Si tu cuenta está pendiente de confirmar, te enviamos un enlace nuevo.");
    }

    // ---------------- Activación de cuentas invitadas por el administrador ----------------

    @GetMapping("/activacion")
    public ServicioCuentasInvitadas.DatosActivacion verActivacion(@org.springframework.web.bind.annotation.RequestParam String token,
                                                                   HttpServletRequest peticion) {
        limitador.exigir("activacion:" + peticion.getRemoteAddr(), 60, MINUTO);
        return cuentasInvitadas.consultar(token);
    }

    @PostMapping("/activar")
    public Map<String, String> activar(@RequestBody @jakarta.validation.Valid SolicitudActivacion solicitud,
                                       HttpServletRequest peticion) {
        limitador.exigir("activar:" + peticion.getRemoteAddr(), 30, CUARTO_DE_HORA);
        AppUser usuario = cuentasInvitadas.activar(new ServicioCuentasInvitadas.SolicitudActivar(solicitud.token(),
                solicitud.clave(), solicitud.confirmacion(), Boolean.TRUE.equals(solicitud.aceptaPrivacidad()),
                solicitud.apoderado(), Boolean.TRUE.equals(solicitud.autorizaApoderado())));
        return Map.of("mensaje", "Listo, tu cuenta está activa. Ya puedes iniciar sesión.", "correo", usuario.getEmail());
    }
}

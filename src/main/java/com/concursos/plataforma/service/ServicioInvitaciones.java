package com.concursos.plataforma.service;

import com.concursos.plataforma.model.AccesoConcurso;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.CompetitionStatus;
import com.concursos.plataforma.model.InvitacionConcurso;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.repository.AccesoConcursoRepository;
import com.concursos.plataforma.repository.AppUserRepository;
import com.concursos.plataforma.repository.InvitacionConcursoRepository;
import com.concursos.plataforma.repository.SubmissionRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inscripción de participantes con un código por concurso.
 *
 * Reglas que cuida:
 * - el código solo crea cuentas de Participante, nunca de otro rol;
 * - respeta el vencimiento, la fecha de cierre del concurso, el tope de inscritos y el dominio de correo;
 * - un concurso tiene a lo más un código activo: generar uno nuevo apaga el anterior;
 * - una persona ya registrada puede entrar a otro concurso con el código de ese concurso;
 * - quien se registra y no confirma su correo en 48 horas se borra solo y libera su cupo;
 * - el organizador puede retirar a alguien de su concurso (y su proyecto); esa persona no puede volver con el código.
 *
 * Los cupos se cuentan con los accesos no retirados, y el contador del código se recalcula cada vez,
 * así nunca se descuadra. Una cuenta sin confirmar aparta su cupo mientras su enlace siga vigente:
 * si no lo apartara, 300 personas podrían registrarse a la vez, confirmar todas y pasarse del tope.
 */
@Service
@Transactional
public class ServicioInvitaciones {

    /** Lo que llena la persona al registrarse por primera vez. */
    public record DatosRegistro(String codigo, String nombre, String correo, String clave, String confirmacion,
                                boolean aceptaPrivacidad, String apoderado, boolean autorizaApoderado) {
    }

    /** Condiciones del código que el organizador puede cambiar sin cambiar el código. */
    public record Condiciones(LocalDate venceEn, Integer maximoUsos, String dominio, boolean requiereApoderado) {
    }

    /** Sin 0/O ni 1/I para que nadie se confunda al copiarlo de un afiche. */
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Pattern DOMINIO = Pattern.compile("^[a-z0-9-]+(\\.[a-z0-9-]+)+$");
    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final String CODIGO_NO_VALIDO = "El código no es válido. Revisa que esté bien escrito.";
    private static final Logger registro = LoggerFactory.getLogger(ServicioInvitaciones.class);

    private final InvitacionConcursoRepository invitaciones;
    private final AccesoConcursoRepository accesos;
    private final AppUserRepository usuarios;
    private final SubmissionRepository proyectos;
    private final ParticipationService participacion;
    private final PasswordEncoder codificador;
    private final ServicioVerificacionCorreo verificacion;
    private final Clock reloj;

    public ServicioInvitaciones(InvitacionConcursoRepository invitaciones, AccesoConcursoRepository accesos,
                                AppUserRepository usuarios, SubmissionRepository proyectos,
                                ParticipationService participacion, PasswordEncoder codificador,
                                ServicioVerificacionCorreo verificacion, Clock reloj) {
        this.invitaciones = invitaciones;
        this.accesos = accesos;
        this.usuarios = usuarios;
        this.proyectos = proyectos;
        this.participacion = participacion;
        this.codificador = codificador;
        this.verificacion = verificacion;
        this.reloj = reloj;
    }

    // ---------------- Lado del organizador ----------------

    @Transactional(readOnly = true)
    public Optional<InvitacionConcurso> activa(Competition concurso) {
        return invitaciones.findFirstByConcursoAndActivaTrueOrderByIdDesc(concurso);
    }

    /** Todos los que entraron al concurso con algún código (también los retirados, para que quede registro). */
    @Transactional(readOnly = true)
    public List<AccesoConcurso> inscritos(Competition concurso) {
        return accesos.findByConcursoOrderByIdDesc(concurso);
    }

    /** Ids de las personas que ya subieron proyecto a este concurso (una sola consulta para toda la lista). */
    @Transactional(readOnly = true)
    public Set<Long> conProyecto(Competition concurso) {
        return proyectos.findByCompetitionOrderByIdDesc(concurso).stream()
                .filter(proyecto -> proyecto.getParticipant() != null)
                .map(proyecto -> proyecto.getParticipant().getId())
                .collect(Collectors.toSet());
    }

    /** Crea un código nuevo y desactiva el que hubiera antes (por si se filtró). */
    public InvitacionConcurso generar(Competition concurso, Condiciones condiciones, AppUser creador) {
        if (concurso.getStatus() == CompetitionStatus.EVALUATION || concurso.getStatus() == CompetitionStatus.CLOSED) {
            throw new IllegalArgumentException("Las inscripciones de este concurso ya terminaron, no tiene sentido generar un código");
        }
        validarCondiciones(condiciones, 0);
        invitaciones.findByConcursoAndActivaTrue(concurso).forEach(anterior -> anterior.setActiva(false));

        InvitacionConcurso invitacion = new InvitacionConcurso();
        invitacion.setConcurso(concurso);
        invitacion.setCodigo(codigoNuevo());
        aplicar(invitacion, condiciones);
        invitacion.setCreadaPor(creador);
        invitacion.setCreadaEn(LocalDateTime.now(reloj));
        return invitaciones.save(invitacion);
    }

    /** Cambia cupo, fecha, dominio o autorización sin cambiar el código: los afiches impresos siguen sirviendo. */
    public InvitacionConcurso editarCondiciones(Competition concurso, Condiciones condiciones) {
        InvitacionConcurso actual = activa(concurso)
                .orElseThrow(() -> new IllegalArgumentException("Este concurso no tiene un código activo"));
        InvitacionConcurso invitacion = bloquear(actual);
        recontar(invitacion);
        validarCondiciones(condiciones, invitacion.getUsos());
        aplicar(invitacion, condiciones);
        return invitacion;
    }

    /** Apaga el código: desde ese momento ya nadie más puede registrarse con él. */
    public void desactivar(Competition concurso) {
        invitaciones.findByConcursoAndActivaTrue(concurso).forEach(invitacion -> invitacion.setActiva(false));
    }

    /**
     * Retira a alguien del concurso: deja de verlo, su cupo se libera y no puede volver a entrar con el código.
     * Si se pide, también se retira su proyecto (con sus calificaciones). Su cuenta sigue para los otros concursos.
     */
    public AppUser retirar(Competition concurso, Long usuarioId, boolean retirarProyecto) {
        AppUser usuario = usuarios.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        AccesoConcurso acceso = accesos.findByUsuarioAndConcurso(usuario, concurso)
                .orElseThrow(() -> new IllegalArgumentException("Esa persona no entró con el código de este concurso"));
        if (acceso.isRetirado()) {
            throw new IllegalArgumentException("Esa persona ya fue retirada del concurso");
        }
        InvitacionConcurso invitacion = bloquear(acceso.getInvitacion());
        acceso.retirar(LocalDateTime.now(reloj));
        accesos.flush();
        recontar(invitacion);
        if (retirarProyecto) {
            proyectos.findByParticipantAndCompetition(usuario, concurso).ifPresent(participacion::withdraw);
        }
        return usuario;
    }

    // ---------------- Lado del participante ----------------

    /** Revisa el código antes de mostrar el formulario, para no hacer llenar datos en vano. */
    @Transactional(readOnly = true)
    public InvitacionConcurso consultar(String codigo) {
        InvitacionConcurso invitacion = invitaciones.findByCodigo(normalizarCodigo(codigo))
                .orElseThrow(() -> new IllegalArgumentException(CODIGO_NO_VALIDO));
        exigirDisponible(invitacion);
        return invitacion;
    }

    /** Crea la cuenta de Participante ligada al concurso y le manda el correo de confirmación. */
    public AppUser registrar(DatosRegistro datos) {
        String nombre = datos.nombre() == null ? "" : datos.nombre().trim();
        String correo = datos.correo() == null ? "" : datos.correo().trim().toLowerCase();
        if (nombre.length() < 3) throw new IllegalArgumentException("Escribe tu nombre completo");
        if (nombre.length() > 120) throw new IllegalArgumentException("El nombre no puede superar 120 caracteres");
        if (!CORREO.matcher(correo).matches() || correo.length() > 160) throw new IllegalArgumentException("Escribe un correo válido");
        if (datos.clave() == null || datos.clave().length() < 8) {
            throw new IllegalArgumentException("La contraseña requiere al menos 8 caracteres");
        }
        if (!datos.clave().equals(datos.confirmacion())) throw new IllegalArgumentException("Las contraseñas no coinciden");
        if (!datos.aceptaPrivacidad()) {
            throw new IllegalArgumentException("Para crear tu cuenta debes aceptar la política de privacidad");
        }

        // Bloqueo la fila del código para que el tope de inscritos se respete aunque lleguen muchos a la vez
        InvitacionConcurso invitacion = invitaciones.buscarParaUsar(normalizarCodigo(datos.codigo()))
                .orElseThrow(() -> new IllegalArgumentException(CODIGO_NO_VALIDO));
        // Antes de mirar el tope, suelto los cupos de quienes no confirmaron a tiempo
        liberarCupos(invitacion);
        exigirDisponible(invitacion);
        String apoderado = exigirApoderado(invitacion, datos.apoderado(), datos.autorizaApoderado());
        if (!invitacion.aceptaCorreo(correo)) {
            throw new IllegalArgumentException("Este concurso solo acepta correos @" + invitacion.getDominioPermitido());
        }
        Optional<AppUser> existente = usuarios.findByEmail(correo);
        if (existente.isPresent() && !existente.get().isCorreoVerificado()) {
            throw new IllegalArgumentException("Ya te registraste con ese correo. Revisa tu bandeja (y spam) o pide otro enlace desde el inicio de sesión.");
        }
        if (existente.isPresent()) {
            throw new IllegalArgumentException("Ya tienes una cuenta con ese correo. Inicia sesión y, en «Mis proyectos», agrega el código de este concurso.");
        }

        LocalDateTime ahora = LocalDateTime.now(reloj);
        AppUser usuario = new AppUser(nombre, correo, codificador.encode(datos.clave()), Role.PARTICIPANT);
        usuario.setActive(true);
        usuario.setCorreoVerificado(false);
        usuario.setInvitacion(invitacion);
        usuario.setCreadoEn(ahora);
        usuario.setAceptoPrivacidadEn(ahora);
        usuarios.save(usuario);
        crearAcceso(usuario, invitacion, apoderado, ahora);

        verificacion.enviarEnlace(usuario);
        return usuario;
    }

    /** Un participante que ya tiene cuenta entra a otro concurso con el código de ese concurso. */
    public Competition unirseConCodigo(AppUser usuario, String codigo, String apoderado, boolean autorizaApoderado) {
        if (usuario.getRole() != Role.PARTICIPANT) {
            throw new IllegalArgumentException("Solo los participantes pueden inscribirse con un código");
        }
        InvitacionConcurso invitacion = invitaciones.buscarParaUsar(normalizarCodigo(codigo))
                .orElseThrow(() -> new IllegalArgumentException(CODIGO_NO_VALIDO));
        Competition concurso = invitacion.getConcurso();
        Optional<AccesoConcurso> previo = accesos.findByUsuarioAndConcurso(usuario, concurso);
        if (previo.isPresent()) {
            throw new IllegalArgumentException(previo.get().isRetirado()
                    ? "El organizador retiró tu acceso a este concurso"
                    : "Ya estás inscrito en este concurso");
        }
        liberarCupos(invitacion);
        exigirDisponible(invitacion);
        String nombreApoderado = exigirApoderado(invitacion, apoderado, autorizaApoderado);
        if (!invitacion.aceptaCorreo(usuario.getEmail())) {
            throw new IllegalArgumentException("Este concurso solo acepta correos @" + invitacion.getDominioPermitido());
        }
        crearAcceso(usuario, invitacion, nombreApoderado, LocalDateTime.now(reloj));
        return concurso;
    }

    // ---------------- Cupos de quienes no confirmaron ----------------

    /** Cada hora borro las cuentas por código cuyo enlace de confirmación ya venció. */
    @Scheduled(cron = "0 15 * * * *")
    public void limpiarCuentasSinConfirmar() {
        Set<String> codigos = usuarios.findByCorreoVerificadoFalseAndInvitacionIsNotNull().stream()
                .map(usuario -> usuario.getInvitacion().getCodigo())
                .collect(Collectors.toSet());
        // Bloqueo cada código igual que en el registro, para que el contador no se cruce
        int liberados = codigos.stream()
                .map(invitaciones::buscarParaUsar)
                .flatMap(Optional::stream)
                .mapToInt(this::liberarCupos)
                .sum();
        if (liberados > 0) {
            registro.info("Se liberaron {} cupo(s) de cuentas que no confirmaron su correo", liberados);
        }
    }

    /**
     * Borra las cuentas sin confirmar de este código cuyo enlace ya venció y recalcula los cupos.
     * No borro a quien el organizador retiró: si lo borrara, podría volver a registrarse como si nada.
     */
    int liberarCupos(InvitacionConcurso invitacion) {
        int liberados = 0;
        for (AccesoConcurso acceso : accesos.findByInvitacion(invitacion)) {
            AppUser usuario = acceso.getUsuario();
            boolean borrable = !usuario.isCorreoVerificado()
                    && !acceso.isRetirado()
                    && !accesos.existsByUsuarioAndRetiradoTrue(usuario)
                    && !verificacion.tieneEnlaceVigente(usuario);
            if (borrable) {
                accesos.deleteByUsuario(usuario);
                verificacion.borrarCuentaSinConfirmar(usuario);
                liberados++;
            }
        }
        recontar(invitacion);
        return liberados;
    }

    // ---------------- Apoyo ----------------

    private void crearAcceso(AppUser usuario, InvitacionConcurso invitacion, String apoderado, LocalDateTime ahora) {
        AccesoConcurso acceso = new AccesoConcurso();
        acceso.setUsuario(usuario);
        acceso.setConcurso(invitacion.getConcurso());
        acceso.setInvitacion(invitacion);
        acceso.setUnidoEn(ahora);
        if (apoderado != null) acceso.registrarApoderado(apoderado, ahora);
        accesos.saveAndFlush(acceso);
        recontar(invitacion);
    }

    /** El contador del código siempre sale de contar los accesos vigentes. */
    private void recontar(InvitacionConcurso invitacion) {
        invitacion.setUsos((int) accesos.countByInvitacionAndRetiradoFalse(invitacion));
    }

    private InvitacionConcurso bloquear(InvitacionConcurso invitacion) {
        return invitaciones.buscarParaUsar(invitacion.getCodigo()).orElse(invitacion);
    }

    private void exigirDisponible(InvitacionConcurso invitacion) {
        invitacion.motivoNoDisponible(hoy()).ifPresent(motivo -> {
            throw new IllegalArgumentException(motivo);
        });
    }

    /** Si el concurso es para menores, pide el nombre del apoderado y su autorización. Devuelve el nombre limpio. */
    private String exigirApoderado(InvitacionConcurso invitacion, String apoderado, boolean autoriza) {
        if (!invitacion.isRequiereApoderado()) return null;
        String nombre = apoderado == null ? "" : apoderado.trim();
        if (nombre.length() < 3 || nombre.length() > 120) {
            throw new IllegalArgumentException("Escribe el nombre completo de tu padre, madre o apoderado");
        }
        if (!autoriza) {
            throw new IllegalArgumentException("Este concurso necesita la autorización de tu padre, madre o apoderado");
        }
        return nombre;
    }

    private void validarCondiciones(Condiciones condiciones, int ocupados) {
        if (condiciones.venceEn() != null && condiciones.venceEn().isBefore(hoy())) {
            throw new IllegalArgumentException("La fecha de vencimiento no puede ser anterior a hoy");
        }
        if (condiciones.maximoUsos() != null && condiciones.maximoUsos() < 1) {
            throw new IllegalArgumentException("El máximo de inscritos debe ser al menos 1");
        }
        if (condiciones.maximoUsos() != null && condiciones.maximoUsos() < ocupados) {
            throw new IllegalArgumentException("Ya hay " + ocupados + " inscritos; el máximo no puede ser menor");
        }
        normalizarDominio(condiciones.dominio());
    }

    private void aplicar(InvitacionConcurso invitacion, Condiciones condiciones) {
        invitacion.setVenceEn(condiciones.venceEn());
        invitacion.setMaximoUsos(condiciones.maximoUsos());
        invitacion.setDominioPermitido(normalizarDominio(condiciones.dominio()));
        invitacion.setRequiereApoderado(condiciones.requiereApoderado());
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    /** Acepta el código con o sin guion, en minúsculas o con espacios: "7k29 qxma" → "7K29-QXMA". */
    static String normalizarCodigo(String codigo) {
        if (codigo == null) return "";
        String limpio = codigo.toUpperCase().replaceAll("[^A-Z0-9]", "");
        return limpio.length() == 8 ? limpio.substring(0, 4) + "-" + limpio.substring(4) : limpio;
    }

    /** "@UNE.edu.pe " → "une.edu.pe". Vacío significa sin restricción. */
    static String normalizarDominio(String dominio) {
        if (dominio == null || dominio.isBlank()) return null;
        String limpio = dominio.trim().toLowerCase();
        if (limpio.startsWith("@")) limpio = limpio.substring(1);
        if (!DOMINIO.matcher(limpio).matches() || limpio.length() > 120) {
            throw new IllegalArgumentException("El dominio no es válido. Escríbelo así: une.edu.pe");
        }
        return limpio;
    }

    private String codigoNuevo() {
        String codigo;
        do {
            StringBuilder texto = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                if (i == 4) texto.append('-');
                texto.append(ALFABETO.charAt(Tokens.azar(ALFABETO.length())));
            }
            codigo = texto.toString();
        } while (invitaciones.existsByCodigo(codigo));
        return codigo;
    }
}

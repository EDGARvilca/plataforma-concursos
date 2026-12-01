package com.concursos.plataforma.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.concursos.plataforma.model.AccesoConcurso;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.EnlaceSeguro;
import com.concursos.plataforma.model.Institution;
import com.concursos.plataforma.model.InvitacionConcurso;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.repository.AccesoConcursoRepository;
import com.concursos.plataforma.repository.AppUserRepository;
import com.concursos.plataforma.repository.InstitutionRepository;
import com.concursos.plataforma.repository.InvitacionConcursoRepository;
import com.concursos.plataforma.service.ServicioCuentasInvitadas.SolicitudActivar;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Cuentas que crea otra persona: invitar, activar (con privacidad y apoderado) e importar listas. */
@ExtendWith(MockitoExtension.class)
class ServicioCuentasInvitadasTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneId.of("America/Lima"));

    @Mock private AppUserRepository usuarios;
    @Mock private InstitutionRepository instituciones;
    @Mock private AccesoConcursoRepository accesos;
    @Mock private InvitacionConcursoRepository codigos;
    @Mock private ServicioEnlaces enlaces;
    @Mock private PasswordEncoder codificador;
    @Mock private ServicioCorreo correo;

    private ServicioCuentasInvitadas servicio;
    private final AppUser admin = new AppUser("Admin Demo", "admin@demo.pe", "h", Role.ADMIN);

    @BeforeEach
    void preparar() {
        servicio = new ServicioCuentasInvitadas(usuarios, instituciones, accesos, codigos, enlaces, codificador, correo, RELOJ);
        lenient().when(usuarios.save(any(AppUser.class))).thenAnswer(llamada -> llamada.getArgument(0));
        lenient().when(codificador.encode(anyString())).thenAnswer(llamada -> "hash:" + llamada.getArgument(0));
        lenient().when(correo.enlace(anyString())).thenAnswer(llamada -> "http://localhost:8080" + llamada.getArgument(0));
        lenient().when(enlaces.crear(any(), any(), any())).thenReturn("token123");
    }

    @Test
    void invitarCreaLaCuentaPendienteSinQueElAdminConozcaLaClaveYMandaElEnlace() {
        AppUser jurado = servicio.invitarPersonal("María López", "MARIA@correo.pe ", Role.JUDGE, (Long) null, admin);

        assertThat(jurado.getEmail()).isEqualTo("maria@correo.pe");
        assertThat(jurado.isInvitacionPendiente()).isTrue();
        assertThat(jurado.isSoloSusConcursos()).isFalse();
        verify(enlaces).crear(jurado, EnlaceSeguro.Tipo.ACTIVAR_CUENTA, ServicioCuentasInvitadas.VIGENCIA);
        verify(correo).enviar(eq("maria@correo.pe"), anyString(), contains("/activar-cuenta?token=token123"));
    }

    @Test
    void elAdministradorNoInvitaParticipantesSueltos() {
        assertThatThrownBy(() -> servicio.invitarPersonal("Ana Torres", "ana@correo.pe", Role.PARTICIPANT, (Long) null, admin))
                .hasMessageContaining("desde su concurso");
    }

    @Test
    void noInvitaUnCorreoQueYaTieneCuenta() {
        when(usuarios.findByEmail("maria@correo.pe")).thenReturn(Optional.of(new AppUser()));

        assertThatThrownBy(() -> servicio.invitarPersonal("María López", "maria@correo.pe", Role.JUDGE, (Long) null, admin))
                .hasMessageContaining("Ya existe");
    }

    private AppUser pendienteConEnlace() {
        AppUser persona = new AppUser("Lucía Prado", "lucia@correo.pe", "azar", Role.PARTICIPANT);
        persona.setInvitacionPendiente(true);
        EnlaceSeguro enlace = new EnlaceSeguro(persona, EnlaceSeguro.Tipo.ACTIVAR_CUENTA, "h", java.time.LocalDateTime.now(RELOJ).plusDays(1));
        when(enlaces.vigente(eq("abc"), eq(EnlaceSeguro.Tipo.ACTIVAR_CUENTA), anyString())).thenReturn(enlace);
        lenient().when(enlaces.usar(eq("abc"), eq(EnlaceSeguro.Tipo.ACTIVAR_CUENTA), anyString())).thenReturn(persona);
        return persona;
    }

    @Test
    void activarPoneLaClaveDeLaPersonaYRegistraQueAceptoLaPrivacidad() {
        AppUser persona = pendienteConEnlace();

        servicio.activar(new SolicitudActivar("abc", "MiClave2026", "MiClave2026", true, null, false));

        assertThat(persona.getPassword()).isEqualTo("hash:MiClave2026");
        assertThat(persona.isInvitacionPendiente()).isFalse();
        assertThat(persona.isCorreoVerificado()).isTrue();
        assertThat(persona.getAceptoPrivacidadEn()).isNotNull();
        verify(enlaces).usar(eq("abc"), eq(EnlaceSeguro.Tipo.ACTIVAR_CUENTA), anyString());
    }

    @Test
    void sinAceptarLaPrivacidadNoSeActiva() {
        assertThatThrownBy(() -> servicio.activar(new SolicitudActivar("abc", "MiClave2026", "MiClave2026", false, null, false)))
                .hasMessageContaining("política de privacidad");
    }

    @Test
    void siSuConcursoEsParaMenoresPideLaAutorizacionDelApoderadoAlActivar() {
        AppUser persona = pendienteConEnlace();
        Competition concurso = new Competition();
        AccesoConcurso acceso = new AccesoConcurso();
        acceso.setUsuario(persona);
        acceso.setConcurso(concurso);
        InvitacionConcurso codigo = new InvitacionConcurso();
        codigo.setRequiereApoderado(true);
        when(accesos.findByUsuarioAndRetiradoFalse(persona)).thenReturn(List.of(acceso));
        when(codigos.findFirstByConcursoAndActivaTrueOrderByIdDesc(concurso)).thenReturn(Optional.of(codigo));

        assertThat(servicio.consultar("abc").requiereApoderado()).isTrue();
        assertThatThrownBy(() -> servicio.activar(new SolicitudActivar("abc", "MiClave2026", "MiClave2026", true, null, false)))
                .hasMessageContaining("apoderado");

        servicio.activar(new SolicitudActivar("abc", "MiClave2026", "MiClave2026", true, "Rosa Prado", true));
        assertThat(acceso.getApoderado()).isEqualTo("Rosa Prado");
    }

    @Test
    void importarInvitaLasFilasBuenasYExplicaLasMalasSinFrenarAlResto() {
        Institution santaRosa = new Institution();
        santaRosa.setName("Colegio Santa Rosa");
        when(instituciones.findAll()).thenReturn(List.of(santaRosa));
        lenient().when(usuarios.findByEmail("repetido@correo.pe")).thenReturn(Optional.of(new AppUser()));
        String csv = """
                Nombre completo;Correo;Rol;Institución (opcional)
                Ana Torres;ana@correo.pe;Jurado;colegio santa rosa
                Beto Díaz;beto@correo.pe;ORGANIZADOR;
                Caro Paz;caro@correo.pe;Presidente;
                Dani Ruiz;repetido@correo.pe;Jurado;
                Eva Soto;eva@correo.pe;Jurado;Colegio Inventado
                Fer Gil;fer@correo.pe;Participante;
                ;;;
                """;

        var resultado = servicio.importarPersonal(new MockMultipartFile("archivo", "lista.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)), admin);

        assertThat(resultado.invitados()).isEqualTo(2);
        assertThat(resultado.errores()).extracting(ServicioCuentasInvitadas.FilaConError::fila).containsExactly(4, 5, 6, 7);
        assertThat(resultado.errores().get(0).motivo()).contains("Rol no reconocido");
        assertThat(resultado.errores().get(1).motivo()).contains("Ya existe");
        assertThat(resultado.errores().get(2).motivo()).contains("no está registrada");
        assertThat(resultado.errores().get(3).motivo()).contains("desde su concurso");

        ArgumentCaptor<AppUser> guardados = ArgumentCaptor.forClass(AppUser.class);
        verify(usuarios, times(2)).save(guardados.capture());
        assertThat(guardados.getAllValues().get(0).getInstitution()).isSameAs(santaRosa);
        assertThat(guardados.getAllValues().get(1).getRole()).isEqualTo(Role.ORGANIZER);
    }

    @Test
    void rechazaArchivosQueNoSonExcelNiCsv() {
        assertThatThrownBy(() -> servicio.importarPersonal(new MockMultipartFile("archivo", "lista.pdf", null, new byte[] {1}), admin))
                .hasMessageContaining("Excel");
    }

    @Test
    void laPlantillaEsUnExcelValido() throws Exception {
        assertThat(servicio.plantillaPersonal()).startsWith('P', 'K'); // los .xlsx son archivos ZIP
    }
}

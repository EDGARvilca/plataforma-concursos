package com.concursos.plataforma.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.concursos.plataforma.model.AccesoConcurso;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.CompetitionStatus;
import com.concursos.plataforma.model.InvitacionConcurso;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.model.Submission;
import com.concursos.plataforma.repository.AccesoConcursoRepository;
import com.concursos.plataforma.repository.AppUserRepository;
import com.concursos.plataforma.repository.InvitacionConcursoRepository;
import com.concursos.plataforma.repository.SubmissionRepository;
import com.concursos.plataforma.service.ServicioInvitaciones.Condiciones;
import com.concursos.plataforma.service.ServicioInvitaciones.DatosRegistro;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Reglas del registro con código: rol fijo, fechas, cupos, dominio, privacidad, apoderado y retiros. */
@ExtendWith(MockitoExtension.class)
class ServicioInvitacionesTest {

    /** Hoy, para las pruebas, siempre es el 15 de noviembre de 2026 en Lima. */
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-15T15:00:00Z"), ZoneId.of("America/Lima"));
    private static final LocalDate HOY = LocalDate.of(2026, 11, 15);

    @Mock private InvitacionConcursoRepository invitaciones;
    @Mock private AccesoConcursoRepository accesos;
    @Mock private AppUserRepository usuarios;
    @Mock private SubmissionRepository proyectos;
    @Mock private ParticipationService participacion;
    @Mock private PasswordEncoder codificador;
    @Mock private ServicioVerificacionCorreo verificacion;
    @Mock private ServicioCuentasInvitadas cuentasInvitadas;

    private ServicioInvitaciones servicio;
    private Competition concurso;
    private InvitacionConcurso invitacion;

    @BeforeEach
    void preparar() {
        servicio = new ServicioInvitaciones(invitaciones, accesos, usuarios, proyectos, participacion, codificador,
                verificacion, cuentasInvitadas, RELOJ);
        concurso = new Competition();
        concurso.setStatus(CompetitionStatus.OPEN);
        invitacion = invitacionDe(concurso, "7K29-QXMA");
        lenient().when(usuarios.save(any(AppUser.class))).thenAnswer(llamada -> llamada.getArgument(0));
        lenient().when(codificador.encode(anyString())).thenReturn("hash");
    }

    private InvitacionConcurso invitacionDe(Competition deConcurso, String codigo) {
        InvitacionConcurso nueva = new InvitacionConcurso();
        nueva.setConcurso(deConcurso);
        nueva.setCodigo(codigo);
        lenient().when(invitaciones.buscarParaUsar(codigo)).thenReturn(Optional.of(nueva));
        return nueva;
    }

    private DatosRegistro datos(String correo) {
        return new DatosRegistro("7k29 qxma", "Ana Torres", correo, "Clave1234", "Clave1234", true, null, false);
    }

    private AppUser registrar(String correo) {
        return servicio.registrar(datos(correo));
    }

    private AccesoConcurso accesoGuardado() {
        ArgumentCaptor<AccesoConcurso> captor = ArgumentCaptor.forClass(AccesoConcurso.class);
        verify(accesos).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    // ---------------- Registro ----------------

    @Test
    void creaUnParticipanteConSuAccesoYSinConfirmar() {
        AppUser usuario = registrar("ana@une.edu.pe");

        assertThat(usuario.getRole()).isEqualTo(Role.PARTICIPANT);
        assertThat(usuario.isCorreoVerificado()).isFalse();
        assertThat(usuario.isSoloSusConcursos()).isTrue();
        assertThat(usuario.getAceptoPrivacidadEn()).isNotNull();
        assertThat(accesoGuardado().getConcurso()).isSameAs(concurso);
        verify(verificacion).enviarEnlace(usuario);
    }

    @Test
    void sinAceptarLaPrivacidadNoSeCreaLaCuenta() {
        var sinPrivacidad = new DatosRegistro("7K29-QXMA", "Ana Torres", "ana@une.edu.pe", "Clave1234", "Clave1234",
                false, null, false);

        assertThatThrownBy(() -> servicio.registrar(sinPrivacidad)).hasMessageContaining("política de privacidad");
        verify(usuarios, never()).save(any());
    }

    @Test
    void siElConcursoPideApoderadoHayQueDarSuNombreYAutorizacion() {
        invitacion.setRequiereApoderado(true);

        assertThatThrownBy(() -> registrar("ana@une.edu.pe")).hasMessageContaining("apoderado");

        servicio.registrar(new DatosRegistro("7K29-QXMA", "Ana Torres", "ana@une.edu.pe", "Clave1234", "Clave1234",
                true, "Rosa Torres", true));
        assertThat(accesoGuardado().getApoderado()).isEqualTo("Rosa Torres");
    }

    @Test
    void rechazaUnCodigoVencidoPeroElDiaDelVencimientoTodaviaSirve() {
        invitacion.setVenceEn(HOY.minusDays(1));
        assertThatThrownBy(() -> registrar("ana@une.edu.pe")).hasMessageContaining("venció");

        invitacion.setVenceEn(HOY);
        assertThat(registrar("ana@une.edu.pe").getRole()).isEqualTo(Role.PARTICIPANT);
    }

    @Test
    void dejaDeServirCuandoCierranLasInscripcionesDelConcursoAunqueElCodigoSigaVigente() {
        invitacion.setVenceEn(HOY.plusDays(20));
        concurso.setEndDate(HOY.minusDays(1));

        assertThatThrownBy(() -> registrar("ana@une.edu.pe")).hasMessageContaining("inscripciones del concurso ya cerraron");
    }

    @Test
    void rechazaCuandoLosCuposEstanOcupados() {
        invitacion.setMaximoUsos(1);
        when(accesos.countByInvitacionAndRetiradoFalse(invitacion)).thenReturn(1L);

        assertThatThrownBy(() -> registrar("ana@une.edu.pe")).hasMessageContaining("máximo");
    }

    @Test
    void rechazaCorreosDeOtroDominioOParecidos() {
        invitacion.setDominioPermitido("une.edu.pe");

        assertThatThrownBy(() -> registrar("ana@gmail.com")).hasMessageContaining("@une.edu.pe");
        assertThatThrownBy(() -> registrar("ana@falsoune.edu.pe")).hasMessageContaining("@une.edu.pe");
    }

    @Test
    void rechazaCodigoDesactivadoOConcursoSinInscripciones() {
        invitacion.setActiva(false);
        assertThatThrownBy(() -> registrar("ana@une.edu.pe")).hasMessageContaining("desactivado");

        invitacion.setActiva(true);
        concurso.setStatus(CompetitionStatus.EVALUATION);
        assertThatThrownBy(() -> registrar("ana@une.edu.pe")).hasMessageContaining("inscripciones");
    }

    @Test
    void siYaTieneCuentaLeExplicaComoAgregarElCodigo() {
        when(usuarios.findByEmail("ana@une.edu.pe")).thenReturn(Optional.of(new AppUser()));

        assertThatThrownBy(() -> registrar("ANA@une.edu.pe ")).hasMessageContaining("agrega el código");
    }

    @Test
    void siSeRegistroYNoConfirmoSeLoRecuerda() {
        AppUser pendiente = new AppUser();
        pendiente.setCorreoVerificado(false);
        when(usuarios.findByEmail("ana@une.edu.pe")).thenReturn(Optional.of(pendiente));

        assertThatThrownBy(() -> registrar("ana@une.edu.pe")).hasMessageContaining("Ya te registraste");
    }

    @Test
    void rechazaContrasenasQueNoCoinciden() {
        assertThatThrownBy(() -> servicio.registrar(new DatosRegistro("7K29-QXMA", "Ana Torres", "ana@une.edu.pe",
                "Clave1234", "Otra12345", true, null, false))).hasMessageContaining("no coinciden");
    }

    // ---------------- Otro concurso con la misma cuenta ----------------

    @Test
    void unaPersonaConCuentaPuedeEntrarAOtroConcursoConSuCodigo() {
        Competition feria = new Competition();
        feria.setStatus(CompetitionStatus.OPEN);
        invitacionDe(feria, "FERI-A234");
        AppUser ana = new AppUser("Ana Torres", "ana@une.edu.pe", "hash", Role.PARTICIPANT);

        assertThat(servicio.unirseConCodigo(ana, "feri-a234", null, false)).isSameAs(feria);
        assertThat(accesoGuardado().getUsuario()).isSameAs(ana);
    }

    @Test
    void quienFueRetiradoNoPuedeVolverAEntrarConElCodigo() {
        AppUser ana = new AppUser("Ana Torres", "ana@une.edu.pe", "hash", Role.PARTICIPANT);
        AccesoConcurso retirado = new AccesoConcurso();
        retirado.retirar(LocalDateTime.now(RELOJ));
        when(accesos.findByUsuarioAndConcurso(ana, concurso)).thenReturn(Optional.of(retirado));

        assertThatThrownBy(() -> servicio.unirseConCodigo(ana, "7K29-QXMA", null, false)).hasMessageContaining("retiró");
    }

    @Test
    void unJuradoNoPuedeUsarCodigosDeParticipante() {
        AppUser jurado = new AppUser("Jurado", "jurado@x.pe", "hash", Role.JUDGE);

        assertThatThrownBy(() -> servicio.unirseConCodigo(jurado, "7K29-QXMA", null, false))
                .hasMessageContaining("Solo los participantes");
    }

    // ---------------- Cupos de quienes no confirman ----------------

    private AccesoConcurso pendienteSinConfirmar(String correo) {
        AppUser pendiente = new AppUser("Pendiente", correo, "hash", Role.PARTICIPANT);
        pendiente.setCorreoVerificado(false);
        AccesoConcurso acceso = new AccesoConcurso();
        acceso.setUsuario(pendiente);
        acceso.setInvitacion(invitacion);
        return acceso;
    }

    @Test
    void borraAQuienNoConfirmoATiempoYAQuienSiGuardaSuCupo() {
        AccesoConcurso vencido = pendienteSinConfirmar("nadie@une.edu.pe");
        AccesoConcurso vigente = pendienteSinConfirmar("beto@une.edu.pe");
        when(accesos.findByInvitacion(invitacion)).thenReturn(List.of(vencido, vigente));
        when(verificacion.tieneEnlaceVigente(vencido.getUsuario())).thenReturn(false);
        when(verificacion.tieneEnlaceVigente(vigente.getUsuario())).thenReturn(true);

        assertThat(servicio.liberarCupos(invitacion)).isEqualTo(1);
        verify(verificacion).borrarCuentaSinConfirmar(vencido.getUsuario());
        verify(verificacion, never()).borrarCuentaSinConfirmar(vigente.getUsuario());
    }

    @Test
    void noBorraAQuienElOrganizadorRetiroAunqueNoHayaConfirmado() {
        AccesoConcurso retirado = pendienteSinConfirmar("intruso@une.edu.pe");
        retirado.retirar(LocalDateTime.now(RELOJ));
        when(accesos.findByInvitacion(invitacion)).thenReturn(List.of(retirado));

        assertThat(servicio.liberarCupos(invitacion)).isZero();
        verify(verificacion, never()).borrarCuentaSinConfirmar(any());
    }

    // ---------------- Organizador ----------------

    @Test
    void generarUnCodigoNuevoApagaElAnterior() {
        InvitacionConcurso anterior = new InvitacionConcurso();
        when(invitaciones.findByConcursoAndActivaTrue(concurso)).thenReturn(List.of(anterior));
        when(invitaciones.save(any(InvitacionConcurso.class))).thenAnswer(llamada -> llamada.getArgument(0));

        InvitacionConcurso nueva = servicio.generar(concurso, new Condiciones(HOY.plusDays(10), 300, "@UNE.edu.pe", true),
                new AppUser());

        assertThat(anterior.isActiva()).isFalse();
        assertThat(nueva.getCodigo()).matches("[A-HJ-NP-Z2-9]{4}-[A-HJ-NP-Z2-9]{4}");
        assertThat(nueva.getDominioPermitido()).isEqualTo("une.edu.pe");
        assertThat(nueva.isRequiereApoderado()).isTrue();
    }

    @Test
    void editarCondicionesConservaElCodigoYNoBajaElTopePorDebajoDeLosInscritos() {
        when(invitaciones.findFirstByConcursoAndActivaTrueOrderByIdDesc(concurso)).thenReturn(Optional.of(invitacion));
        when(accesos.countByInvitacionAndRetiradoFalse(invitacion)).thenReturn(5L);

        servicio.editarCondiciones(concurso, new Condiciones(HOY.plusDays(30), 400, null, false));
        assertThat(invitacion.getCodigo()).isEqualTo("7K29-QXMA");
        assertThat(invitacion.getMaximoUsos()).isEqualTo(400);

        assertThatThrownBy(() -> servicio.editarCondiciones(concurso, new Condiciones(null, 3, null, false)))
                .hasMessageContaining("Ya hay 5 inscritos");
    }

    @Test
    void noGeneraCodigosCuandoLasInscripcionesYaTerminaron() {
        concurso.setStatus(CompetitionStatus.EVALUATION);

        assertThatThrownBy(() -> servicio.generar(concurso, new Condiciones(null, null, null, false), new AppUser()))
                .hasMessageContaining("ya terminaron");
    }

    @Test
    void noGeneraConFechaPasadaNiTopeCero() {
        assertThatThrownBy(() -> servicio.generar(concurso, new Condiciones(HOY.minusDays(1), null, null, false), new AppUser()))
                .hasMessageContaining("anterior a hoy");
        assertThatThrownBy(() -> servicio.generar(concurso, new Condiciones(null, 0, null, false), new AppUser()))
                .hasMessageContaining("al menos 1");
    }

    @Test
    void retirarLiberaElCupoYSiSePideTambienRetiraElProyecto() {
        AppUser intruso = new AppUser("Intruso", "intruso@une.edu.pe", "hash", Role.PARTICIPANT);
        AccesoConcurso acceso = new AccesoConcurso();
        acceso.setUsuario(intruso);
        acceso.setInvitacion(invitacion);
        Submission proyecto = new Submission();
        when(usuarios.findById(9L)).thenReturn(Optional.of(intruso));
        when(accesos.findByUsuarioAndConcurso(intruso, concurso)).thenReturn(Optional.of(acceso));
        when(proyectos.findByParticipantAndCompetition(intruso, concurso)).thenReturn(Optional.of(proyecto));

        servicio.retirar(concurso, 9L, true);

        assertThat(acceso.isRetirado()).isTrue();
        verify(participacion).withdraw(proyecto);
    }

    @Test
    void soloSePuedeRetirarAQuienEntroConElCodigoDeEseConcurso() {
        AppUser otro = new AppUser("Otro", "otro@x.pe", "hash", Role.PARTICIPANT);
        when(usuarios.findById(9L)).thenReturn(Optional.of(otro));

        assertThatThrownBy(() -> servicio.retirar(concurso, 9L, false)).hasMessageContaining("no entró con el código");
    }

    // ---------------- Participantes invitados por el organizador ----------------

    @Test
    void invitarUnParticipanteNuevoCreaSuCuentaPendienteYLoInscribeSinOcuparCupoDelCodigo() {
        AppUser nuevo = new AppUser("Lucía Prado", "lucia@correo.pe", "azar", Role.PARTICIPANT);
        when(cuentasInvitadas.crearPendiente("Lucía Prado", "lucia@correo.pe", Role.PARTICIPANT, null, true)).thenReturn(nuevo);

        servicio.invitarParticipante(concurso, " Lucía  Prado ", "LUCIA@correo.pe", new AppUser());

        AccesoConcurso acceso = accesoGuardado();
        assertThat(acceso.getConcurso()).isSameAs(concurso);
        assertThat(acceso.getInvitacion()).isNull();
        verify(cuentasInvitadas).enviarInvitacion(any(), any(), any());
    }

    @Test
    void aUnParticipanteQueYaTieneCuentaSoloLoInscribeYLeAvisa() {
        AppUser ana = new AppUser("Ana Torres", "ana@correo.pe", "hash", Role.PARTICIPANT);
        when(usuarios.findByEmail("ana@correo.pe")).thenReturn(Optional.of(ana));

        servicio.invitarParticipante(concurso, "Ana Torres", "ana@correo.pe", new AppUser());

        assertThat(accesoGuardado().getUsuario()).isSameAs(ana);
        verify(cuentasInvitadas).avisarInscripcion(any(), any(), any());
    }

    @Test
    void noInscribeComoParticipanteAUnJuradoNiAQuienFueRetirado() {
        when(usuarios.findByEmail("jurado@x.pe")).thenReturn(Optional.of(new AppUser("Jurado", "jurado@x.pe", "h", Role.JUDGE)));
        assertThatThrownBy(() -> servicio.invitarParticipante(concurso, "Jurado Uno", "jurado@x.pe", new AppUser()))
                .hasMessageContaining("no de un participante");

        AppUser retirado = new AppUser("Beto", "beto@x.pe", "h", Role.PARTICIPANT);
        AccesoConcurso previo = new AccesoConcurso();
        previo.retirar(LocalDateTime.now(RELOJ));
        when(usuarios.findByEmail("beto@x.pe")).thenReturn(Optional.of(retirado));
        when(accesos.findByUsuarioAndConcurso(retirado, concurso)).thenReturn(Optional.of(previo));
        assertThatThrownBy(() -> servicio.invitarParticipante(concurso, "Beto Díaz", "beto@x.pe", new AppUser()))
                .hasMessageContaining("retirada");
    }

    @Test
    void noSeInvitaCuandoLasInscripcionesTerminaron() {
        concurso.setStatus(CompetitionStatus.EVALUATION);

        assertThatThrownBy(() -> servicio.invitarParticipante(concurso, "Ana Torres", "ana@correo.pe", new AppUser()))
                .hasMessageContaining("ya terminaron");
    }

    @Test
    void normalizaElCodigoComoLoEscribaLaGente() {
        assertThat(ServicioInvitaciones.normalizarCodigo(" 7k29 qxma ")).isEqualTo("7K29-QXMA");
        assertThat(ServicioInvitaciones.normalizarCodigo("7K29-QXMA")).isEqualTo("7K29-QXMA");
    }
}

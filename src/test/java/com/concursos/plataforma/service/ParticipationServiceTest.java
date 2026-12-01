package com.concursos.plataforma.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.CompetitionStatus;
import com.concursos.plataforma.model.Evaluation;
import com.concursos.plataforma.model.EvaluationScore;
import com.concursos.plataforma.model.InvitacionConcurso;
import com.concursos.plataforma.model.JudgeAssignment;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.model.Submission;
import com.concursos.plataforma.repository.AccesoConcursoRepository;
import com.concursos.plataforma.repository.CategoryRepository;
import com.concursos.plataforma.repository.CompetitionRepository;
import com.concursos.plataforma.repository.EvaluationRepository;
import com.concursos.plataforma.repository.EvaluationScoreRepository;
import com.concursos.plataforma.repository.JudgeAssignmentRepository;
import com.concursos.plataforma.repository.SubmissionRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Quién ve qué concurso, y qué se borra al retirar un proyecto. */
@ExtendWith(MockitoExtension.class)
class ParticipationServiceTest {

    @Mock private CompetitionRepository competitions;
    @Mock private CategoryRepository categories;
    @Mock private SubmissionRepository submissions;
    @Mock private FileStorageService storage;
    @Mock private AccesoConcursoRepository accesos;
    @Mock private JudgeAssignmentRepository assignments;
    @Mock private EvaluationRepository evaluations;
    @Mock private EvaluationScoreRepository scores;

    private ParticipationService servicio;
    private Competition olimpiada;
    private Competition feria;
    private Competition ciencias;

    @BeforeEach
    void preparar() {
        servicio = new ParticipationService(competitions, categories, submissions, storage, accesos, assignments,
                evaluations, scores);
        olimpiada = abierto(1L);
        feria = abierto(2L);
        ciencias = abierto(3L);
        lenient().when(competitions.findByStatusOrderByEndDateAsc(CompetitionStatus.OPEN))
                .thenReturn(List.of(olimpiada, feria, ciencias));
    }

    private Competition abierto(Long id) {
        Competition concurso = mock(Competition.class);
        lenient().when(concurso.getId()).thenReturn(id);
        lenient().when(concurso.getStatus()).thenReturn(CompetitionStatus.OPEN);
        lenient().when(concurso.getEndDate()).thenReturn(LocalDate.now().plusDays(10));
        return concurso;
    }

    /** Alguien que creó su cuenta con un código y tiene acceso a los concursos indicados. */
    private AppUser invitado(Long... concursosConAcceso) {
        AppUser usuario = new AppUser("Ana", "ana@une.edu.pe", "hash", Role.PARTICIPANT);
        usuario.setInvitacion(new InvitacionConcurso());
        lenient().when(accesos.concursosVisibles(usuario)).thenReturn(List.of(concursosConAcceso));
        return usuario;
    }

    @Test
    void elInvitadoVeSoloLosConcursosALosQueEntroConCodigo() {
        assertThat(servicio.openCompetitions(invitado(1L, 3L))).containsExactly(olimpiada, ciencias);
    }

    @Test
    void unaCuentaCreadaPorElAdministradorVeTodasLasAbiertas() {
        AppUser normal = new AppUser("Beto", "beto@x.pe", "hash", Role.PARTICIPANT);

        assertThat(servicio.openCompetitions(normal)).containsExactly(olimpiada, feria, ciencias);
    }

    @Test
    void elInvitadoNoPuedeInscribirseEnOtroConcursoAunqueSepaSuNumero() {
        when(competitions.findById(2L)).thenReturn(Optional.of(feria));

        assertThatThrownBy(() -> servicio.getOpen(2L, invitado(1L))).hasMessageContaining("no encontrada");
    }

    @Test
    void retirarUnProyectoBorraSusCalificacionesAsignacionesYArchivo() {
        Submission proyecto = new Submission();
        proyecto.setFileStoredName("abc.pdf");
        JudgeAssignment asignacion = new JudgeAssignment();
        Evaluation evaluacion = new Evaluation();
        List<EvaluationScore> puntajes = List.of(new EvaluationScore());
        when(assignments.findBySubmission(proyecto)).thenReturn(List.of(asignacion));
        when(evaluations.findByAssignment(asignacion)).thenReturn(Optional.of(evaluacion));
        when(scores.findByEvaluation(evaluacion)).thenReturn(puntajes);

        servicio.withdraw(proyecto);

        verify(scores).deleteAll(puntajes);
        verify(evaluations).delete(evaluacion);
        verify(assignments).delete(asignacion);
        verify(submissions).delete(proyecto);
        verify(storage).deleteQuietly("submissions", "abc.pdf");
    }
}

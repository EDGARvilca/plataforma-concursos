package com.concursos.plataforma.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.concursos.plataforma.dto.RankingRow;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.CompetitionStatus;
import com.concursos.plataforma.model.Evaluation;
import com.concursos.plataforma.model.EvaluationScore;
import com.concursos.plataforma.model.JudgeAssignment;
import com.concursos.plataforma.model.RubricCriterion;
import com.concursos.plataforma.model.Submission;
import com.concursos.plataforma.repository.EvaluationRepository;
import com.concursos.plataforma.repository.EvaluationScoreRepository;
import com.concursos.plataforma.repository.JudgeAssignmentRepository;
import com.concursos.plataforma.repository.RubricCriterionRepository;
import com.concursos.plataforma.repository.SubmissionRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Desempate del ranking y reglas para enviar una evaluación. */
@ExtendWith(MockitoExtension.class)
class RankingYEvaluacionTest {

    @Mock private JudgeAssignmentRepository assignments;
    @Mock private EvaluationRepository evaluations;
    @Mock private EvaluationScoreRepository scores;
    @Mock private RubricCriterionRepository criteria;
    @Mock private SubmissionRepository submissions;

    private EvaluationService servicio;
    private Competition concurso;
    private RubricCriterion creatividad;   // pesa 60
    private RubricCriterion presentacion;  // pesa 40

    @BeforeEach
    void preparar() {
        servicio = new EvaluationService(assignments, evaluations, scores, criteria, submissions);
        concurso = new Competition();
        concurso.setStatus(CompetitionStatus.EVALUATION);
        creatividad = criterio(1L, 60);
        presentacion = criterio(2L, 40);
        lenient().when(criteria.findByCompetitionOrderById(concurso)).thenReturn(List.of(presentacion, creatividad));
    }

    private RubricCriterion criterio(Long id, double peso) {
        RubricCriterion criterio = mock(RubricCriterion.class);
        lenient().when(criterio.getId()).thenReturn(id);
        lenient().when(criterio.getWeight()).thenReturn(peso);
        lenient().when(criterio.getMaxScore()).thenReturn(20.0);
        return criterio;
    }

    /** Un proyecto con una evaluación enviada (o ninguna si notas es null). */
    private Submission proyecto(String titulo, Double notaCreatividad, Double notaPresentacion) {
        Submission proyecto = new Submission();
        proyecto.setTitle(titulo);
        proyecto.setCompetition(concurso);
        if (notaCreatividad == null) {
            when(assignments.findBySubmission(proyecto)).thenReturn(List.of());
            return proyecto;
        }
        JudgeAssignment asignacion = new JudgeAssignment();
        Evaluation evaluacion = new Evaluation();
        evaluacion.setSubmittedAt(LocalDateTime.now());
        when(assignments.findBySubmission(proyecto)).thenReturn(List.of(asignacion));
        when(evaluations.findByAssignment(asignacion)).thenReturn(Optional.of(evaluacion));
        when(scores.findByEvaluation(evaluacion)).thenReturn(List.of(nota(creatividad, notaCreatividad), nota(presentacion, notaPresentacion)));
        return proyecto;
    }

    private EvaluationScore nota(RubricCriterion criterio, double valor) {
        EvaluationScore nota = new EvaluationScore();
        nota.setCriterion(criterio);
        nota.setScore(valor);
        return nota;
    }

    @Test
    void desempataPorElCriterioDeMayorPesoYSiSiguenIgualesCompartenPuesto() {
        // Los tres sacan 80 %: B gana por creatividad (el criterio que más pesa); A y C empatan en todo
        List<Submission> lista = new ArrayList<>();
        lista.add(proyecto("A", 16.0, 16.0));
        lista.add(proyecto("B", 20.0, 10.0));
        lista.add(proyecto("C", 16.0, 16.0));
        lista.add(proyecto("Sin evaluar", null, null));
        when(submissions.findByCompetitionOrderByIdDesc(concurso)).thenReturn(lista);

        List<RankingRow> ranking = servicio.ranking(concurso);

        assertThat(ranking).extracting(RankingRow::title).containsExactly("B", "A", "C", "Sin evaluar");
        assertThat(ranking).extracting(RankingRow::score).containsExactly(80.0, 80.0, 80.0, 0.0);
        assertThat(ranking).extracting(RankingRow::position).containsExactly(1, 2, 2, 4);
        assertThat(ranking).extracting(RankingRow::tied).containsExactly(false, true, true, false);
        assertThat(ranking.get(1).positionLabel()).isEqualTo("2º (empate)");
    }

    @Test
    void noSeCalificaFueraDeLaFaseDeEvaluacion() {
        JudgeAssignment asignacion = asignacionDe(CompetitionStatus.CLOSED);

        assertThatThrownBy(() -> servicio.submit(asignacion, "", Map.of())).hasMessageContaining("Solo se puede calificar");
        assertThatThrownBy(() -> servicio.saveDraft(asignacion, "", Map.of())).hasMessageContaining("Solo se puede calificar");
    }

    @Test
    void unaEvaluacionEnviadaNoSePuedeReenviar() {
        JudgeAssignment asignacion = asignacionDe(CompetitionStatus.EVALUATION);
        Evaluation enviada = new Evaluation();
        enviada.setSubmittedAt(LocalDateTime.now());
        when(evaluations.findByAssignment(asignacion)).thenReturn(Optional.of(enviada));

        assertThatThrownBy(() -> servicio.submit(asignacion, "", Map.of())).hasMessageContaining("ya fue enviada");
        verify(scores, never()).save(any());
    }

    private JudgeAssignment asignacionDe(CompetitionStatus fase) {
        Competition otro = new Competition();
        otro.setStatus(fase);
        Submission proyecto = new Submission();
        proyecto.setCompetition(otro);
        JudgeAssignment asignacion = new JudgeAssignment();
        asignacion.setSubmission(proyecto);
        return asignacion;
    }
}

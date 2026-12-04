package com.concursos.plataforma.service;

import static com.concursos.plataforma.model.CompetitionStatus.CLOSED;
import static com.concursos.plataforma.model.CompetitionStatus.DRAFT;
import static com.concursos.plataforma.model.CompetitionStatus.EVALUATION;
import static com.concursos.plataforma.model.CompetitionStatus.OPEN;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** El concurso avanza en orden y cada acción respeta su fase. */
class ReglasDeFaseTest {

    @Test
    void avanzaEnOrdenYPermiteVolverDeAbiertoABorrador() {
        assertThatCode(() -> ReglasDeFase.exigirCambio(DRAFT, OPEN, false)).doesNotThrowAnyException();
        assertThatCode(() -> ReglasDeFase.exigirCambio(OPEN, EVALUATION, false)).doesNotThrowAnyException();
        assertThatCode(() -> ReglasDeFase.exigirCambio(EVALUATION, CLOSED, false)).doesNotThrowAnyException();
        assertThatCode(() -> ReglasDeFase.exigirCambio(OPEN, DRAFT, false)).doesNotThrowAnyException();
    }

    @Test
    void noSeSaltanFasesNiSeRetrocedeDesdeEvaluacion() {
        assertThatThrownBy(() -> ReglasDeFase.exigirCambio(DRAFT, EVALUATION, true)).hasMessageContaining("No se puede pasar");
        assertThatThrownBy(() -> ReglasDeFase.exigirCambio(EVALUATION, OPEN, true)).hasMessageContaining("No se puede pasar");
        assertThatThrownBy(() -> ReglasDeFase.exigirCambio(CLOSED, OPEN, true)).hasMessageContaining("No se puede pasar");
    }

    @Test
    void soloUnAdministradorReabreUnConcursoCerrado() {
        assertThatThrownBy(() -> ReglasDeFase.exigirCambio(CLOSED, EVALUATION, false)).hasMessageContaining("administrador");
        assertThatCode(() -> ReglasDeFase.exigirCambio(CLOSED, EVALUATION, true)).doesNotThrowAnyException();
    }

    @Test
    void laRubricaSoloSeEditaAntesDeEvaluarYSoloSeCalificaEnEvaluacion() {
        assertThatCode(() -> ReglasDeFase.exigirRubricaEditable(OPEN)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ReglasDeFase.exigirRubricaEditable(EVALUATION)).hasMessageContaining("rúbrica");
        assertThatThrownBy(() -> ReglasDeFase.exigirEvaluacionAbierta(CLOSED)).hasMessageContaining("Solo se puede calificar");
        assertThatThrownBy(() -> ReglasDeFase.exigirEvaluacionAbierta(OPEN)).hasMessageContaining("Solo se puede calificar");
        assertThatCode(() -> ReglasDeFase.exigirEvaluacionAbierta(EVALUATION)).doesNotThrowAnyException();
    }

    @Test
    void unConcursoNuevoNoPuedeNacerEnEvaluacionNiCerrado() {
        assertThatThrownBy(() -> ReglasDeFase.exigirFaseInicial(CLOSED)).hasMessageContaining("Un concurso nuevo");
        assertThatCode(() -> ReglasDeFase.exigirFaseInicial(null)).doesNotThrowAnyException();
    }

    @Test
    void soloUnBorradorSePuedeEliminar() {
        assertThatCode(() -> ReglasDeFase.exigirEliminable(DRAFT)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ReglasDeFase.exigirEliminable(OPEN)).hasMessageContaining("Solo se puede eliminar");
        assertThatThrownBy(() -> ReglasDeFase.exigirEliminable(EVALUATION)).hasMessageContaining("Solo se puede eliminar");
        assertThatThrownBy(() -> ReglasDeFase.exigirEliminable(CLOSED)).hasMessageContaining("ciérralo");
    }
}

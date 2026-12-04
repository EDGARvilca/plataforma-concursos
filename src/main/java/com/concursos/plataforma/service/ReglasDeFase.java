package com.concursos.plataforma.service;

import com.concursos.plataforma.model.CompetitionStatus;
import java.util.Map;
import java.util.Set;

/**
 * Qué se puede hacer en cada fase del concurso. Lo junto aquí para que las reglas estén en un solo lugar:
 *
 * Borrador → Inscripciones abiertas → En evaluación → Cerrado
 *
 * - Solo se avanza en ese orden. Se permite volver de «Abierto» a «Borrador» por si se abrió antes de tiempo.
 * - Un concurso cerrado no se reabre, salvo que un administrador lo devuelva a evaluación (queda en el historial).
 * - La rúbrica solo se edita antes de evaluar: cambiarla con notas puestas cambiaría el ranking por detrás.
 * - Los jurados solo califican mientras el concurso está «En evaluación».
 * - Las asignaciones de jurados no se tocan con el concurso cerrado.
 */
public final class ReglasDeFase {

    private static final Map<CompetitionStatus, Set<CompetitionStatus>> SIGUIENTES = Map.of(
            CompetitionStatus.DRAFT, Set.of(CompetitionStatus.OPEN),
            CompetitionStatus.OPEN, Set.of(CompetitionStatus.DRAFT, CompetitionStatus.EVALUATION),
            CompetitionStatus.EVALUATION, Set.of(CompetitionStatus.CLOSED),
            CompetitionStatus.CLOSED, Set.of());

    private ReglasDeFase() {
    }

    /** Lanza un error claro si el cambio de fase no está permitido. */
    public static void exigirCambio(CompetitionStatus actual, CompetitionStatus nueva, boolean esAdministrador) {
        if (nueva == null) throw new IllegalArgumentException("Elige la nueva fase del concurso");
        if (actual == nueva) return;
        boolean reabrir = actual == CompetitionStatus.CLOSED && nueva == CompetitionStatus.EVALUATION;
        if (reabrir && esAdministrador) return;
        if (reabrir) {
            throw new IllegalArgumentException("Un concurso cerrado solo lo puede reabrir un administrador");
        }
        if (!SIGUIENTES.get(actual).contains(nueva)) {
            throw new IllegalArgumentException("No se puede pasar de «" + actual.getLabel() + "» a «" + nueva.getLabel()
                    + "». El orden es: Borrador → Inscripciones abiertas → En evaluación → Cerrado.");
        }
    }

    /** Fase con la que se puede crear un concurso. */
    public static void exigirFaseInicial(CompetitionStatus fase) {
        if (fase != null && fase != CompetitionStatus.DRAFT && fase != CompetitionStatus.OPEN) {
            throw new IllegalArgumentException("Un concurso nuevo empieza en «Borrador» o «Inscripciones abiertas»");
        }
    }

    public static void exigirRubricaEditable(CompetitionStatus fase) {
        if (fase == CompetitionStatus.EVALUATION || fase == CompetitionStatus.CLOSED) {
            throw new IllegalArgumentException("La rúbrica ya no se puede cambiar: el concurso está «" + fase.getLabel()
                    + "» y cambiarla alteraría las notas ya puestas");
        }
    }

    public static void exigirEvaluacionAbierta(CompetitionStatus fase) {
        if (fase != CompetitionStatus.EVALUATION) {
            throw new IllegalArgumentException("Solo se puede calificar mientras el concurso está «En evaluación» (ahora está «"
                    + fase.getLabel() + "»)");
        }
    }

    public static void exigirAsignacionesEditables(CompetitionStatus fase) {
        if (fase == CompetitionStatus.CLOSED) {
            throw new IllegalArgumentException("El concurso está cerrado: ya no se pueden cambiar los jurados");
        }
    }

    /**
     * Un concurso solo se elimina mientras es borrador: es para los creados por error. Si ya pasó por
     * inscripciones o evaluación, lo correcto es cerrarlo, así no se pierden notas ni historial.
     */
    public static void exigirEliminable(CompetitionStatus fase) {
        if (fase != CompetitionStatus.DRAFT) {
            throw new IllegalArgumentException("Solo se puede eliminar un concurso en «Borrador» (ahora está «"
                    + fase.getLabel() + "»). Si ya no lo vas a usar, ciérralo.");
        }
    }
}

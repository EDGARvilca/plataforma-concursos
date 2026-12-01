package com.concursos.plataforma.dto;

/**
 * Una fila del ranking: un proyecto con su puntaje promedio entre los jurados que ya evaluaron.
 * El puesto ya viene calculado con el desempate; si dos proyectos siguen iguales, comparten puesto (empate).
 */
public record RankingRow(Long submissionId, String title, String participants, String category,
                         long submittedEvaluations, long assignedJudges, double score, int position, boolean tied) {

    /** Estado de la evaluación del proyecto, mostrado en la tabla del ranking. */
    public String status() {
        if (assignedJudges == 0) return "Sin jurados";
        if (submittedEvaluations == 0) return "Pendiente";
        return submittedEvaluations >= assignedJudges ? "Completo" : "Parcial";
    }

    /** "1º" o "1º (empate)", para los reportes. */
    public String positionLabel() {
        return position + "º" + (tied ? " (empate)" : "");
    }
}

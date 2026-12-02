package com.concursos.plataforma.api;

import com.concursos.plataforma.api.Vistas.CategoriaVista;
import com.concursos.plataforma.api.Vistas.ConcursoVista;
import com.concursos.plataforma.api.Vistas.FilaRankingVista;
import com.concursos.plataforma.api.Vistas.ProyectoVista;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.CompetitionStatus;
import com.concursos.plataforma.model.Submission;
import com.concursos.plataforma.service.CompetitionService;
import com.concursos.plataforma.service.CurrentUserService;
import com.concursos.plataforma.service.EvaluationService;
import com.concursos.plataforma.service.ParticipationService;
import com.concursos.plataforma.service.LimitadorIntentos;
import com.concursos.plataforma.service.ServicioInvitaciones;
import com.concursos.plataforma.dto.RankingRow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Portal del participante: mis proyectos, registro, seguimiento, observaciones y resultados. */
@RestController
@RequestMapping("/api/participante")
public class ControladorParticipante {

    /** Etapas de la línea de tiempo del seguimiento. */
    private static final List<String> ETAPAS = List.of("Inscrito", "Validado", "Evaluación", "Resultado");

    public record ProyectoConEtapa(ProyectoVista proyecto, int etapa) {
    }

    public record DatosInicio(List<ProyectoConEtapa> proyectos, List<ConcursoVista> convocatoriasAbiertas,
                              List<String> etapas) {
    }

    public record DatosRegistro(List<ConcursoVista> convocatorias, ConcursoVista seleccionada,
                                List<CategoriaVista> categorias, ProyectoVista existente) {
    }

    public record DatosSeguimientoProyecto(ProyectoVista proyecto, int etapa, List<String> etapas,
                                   List<String> comentariosJurados, boolean puedeActualizar) {
    }

    public record DatosObservaciones(ProyectoVista proyecto, List<String> comentariosJurados) {
    }

    /** Resultados de un concurso en el que participo; el ranking va vacío hasta que el concurso se cierre. */
    public record ResultadoConcurso(ConcursoVista concurso, boolean publicado, List<FilaRankingVista> ranking,
                                    List<Long> misProyectos) {
    }

    public record SolicitudCodigo(String codigo, String apoderado, Boolean autorizaApoderado) {
    }

    private final CurrentUserService usuarioActual;
    private final ParticipationService participacion;
    private final CompetitionService concursos;
    private final EvaluationService evaluaciones;
    private final ArmadorVistas armador;
    private final ServicioInvitaciones invitaciones;
    private final LimitadorIntentos limitador;

    public ControladorParticipante(CurrentUserService usuarioActual, ParticipationService participacion,
                                   CompetitionService concursos, EvaluationService evaluaciones,
                                   ArmadorVistas armador, ServicioInvitaciones invitaciones,
                                   LimitadorIntentos limitador) {
        this.invitaciones = invitaciones;
        this.limitador = limitador;
        this.usuarioActual = usuarioActual;
        this.participacion = participacion;
        this.concursos = concursos;
        this.evaluaciones = evaluaciones;
        this.armador = armador;
    }

    @GetMapping("/inicio")
    public DatosInicio inicio(Authentication autenticacion) {
        AppUser usuario = usuarioActual.require(autenticacion);
        List<ProyectoConEtapa> proyectos = participacion.submissionsFor(usuario).stream()
                .map(proyecto -> new ProyectoConEtapa(armador.proyecto(proyecto), etapaDe(proyecto))).toList();
        return new DatosInicio(proyectos,
                participacion.openCompetitions(usuario).stream().map(Vistas::concurso).toList(), ETAPAS);
    }

    /** Entrar a otro concurso con su código, ya con la sesión iniciada. */
    @PostMapping("/codigo")
    public ConcursoVista agregarCodigo(@RequestBody SolicitudCodigo solicitud, Authentication autenticacion) {
        AppUser usuario = usuarioActual.require(autenticacion);
        limitador.exigir("codigo-cuenta:" + usuario.getId(), 20, java.time.Duration.ofMinutes(15));
        return Vistas.concurso(invitaciones.unirseConCodigo(usuario, solicitud.codigo(), solicitud.apoderado(),
                Boolean.TRUE.equals(solicitud.autorizaApoderado())));
    }

    @GetMapping("/registro")
    public DatosRegistro datosRegistro(@RequestParam(required = false) Long concursoId, Authentication autenticacion) {
        AppUser usuario = usuarioActual.require(autenticacion);
        List<Competition> abiertas = participacion.openCompetitions(usuario);
        Competition elegida = abiertas.stream()
                .filter(concurso -> concursoId == null || concurso.getId().equals(concursoId))
                .findFirst().orElse(null);
        Submission existente = elegida == null ? null : participacion.findSubmission(usuario, elegida).orElse(null);
        return new DatosRegistro(abiertas.stream().map(Vistas::concurso).toList(),
                elegida == null ? null : Vistas.concurso(elegida),
                elegida == null ? List.of() : concursos.activeCategories(elegida).stream().map(Vistas::categoria).toList(),
                existente == null ? null : armador.proyecto(existente));
    }

    @PostMapping("/registro")
    public ProyectoVista registrar(@RequestParam Long concursoId, @RequestParam(required = false) Long categoriaId,
                                   @RequestParam String titulo, @RequestParam(required = false) String resumen,
                                   @RequestParam(name = "integrantes", required = false) List<String> integrantes,
                                   @RequestParam(required = false) String institucionGrado,
                                   @RequestParam("archivo") MultipartFile archivo, Authentication autenticacion) {
        Submission guardado = participacion.submit(concursoId, categoriaId, titulo, resumen,
                ControladorProyectos.unir(integrantes), institucionGrado, archivo, usuarioActual.require(autenticacion));
        return armador.proyecto(guardado);
    }

    @GetMapping("/proyectos/{id}")
    public DatosSeguimientoProyecto seguimiento(@PathVariable Long id, Authentication autenticacion) {
        Submission proyecto = participacion.getOwned(id, usuarioActual.require(autenticacion));
        return new DatosSeguimientoProyecto(armador.proyecto(proyecto), etapaDe(proyecto), ETAPAS,
                evaluaciones.feedbackFor(proyecto),
                proyecto.getCompetition().getStatus() == CompetitionStatus.OPEN);
    }

    @PostMapping("/proyectos/{id}/archivo")
    public ProyectoVista actualizarArchivo(@PathVariable Long id, @RequestParam("archivo") MultipartFile archivo,
                                           Authentication autenticacion) {
        return armador.proyecto(participacion.updateFile(id, archivo, usuarioActual.require(autenticacion)));
    }

    @GetMapping("/proyectos/{id}/archivo")
    public ResponseEntity<Resource> descargarArchivo(@PathVariable Long id, Authentication autenticacion) {
        Submission proyecto = participacion.getOwned(id, usuarioActual.require(autenticacion));
        return Descargas.archivo(participacion.submissionFile(proyecto), proyecto.getFileOriginalName(), proyecto.getFileContentType());
    }

    @GetMapping("/convocatorias/{id}/bases")
    public ResponseEntity<Resource> descargarBases(@PathVariable Long id, Authentication autenticacion) {
        Competition concurso = participacion.getOpen(id, usuarioActual.require(autenticacion));
        return Descargas.archivo(participacion.basesFile(concurso), concurso.getBasesOriginalName(), concurso.getBasesContentType());
    }

    @GetMapping("/observaciones")
    public List<DatosObservaciones> observaciones(Authentication autenticacion) {
        return participacion.submissionsFor(usuarioActual.require(autenticacion)).stream()
                .map(proyecto -> new DatosObservaciones(armador.proyecto(proyecto), evaluaciones.feedbackFor(proyecto)))
                .toList();
    }

    @GetMapping("/resultados")
    public List<ResultadoConcurso> resultados(Authentication autenticacion) {
        // Agrupo mis proyectos por concurso, respetando el orden en que llegan
        Map<Competition, List<Long>> misProyectosPorConcurso = new LinkedHashMap<>();
        for (Submission proyecto : participacion.submissionsFor(usuarioActual.require(autenticacion))) {
            misProyectosPorConcurso.computeIfAbsent(proyecto.getCompetition(), clave -> new ArrayList<>()).add(proyecto.getId());
        }

        List<ResultadoConcurso> resultados = new ArrayList<>();
        misProyectosPorConcurso.forEach((concurso, misProyectos) -> {
            boolean publicado = concurso.getStatus() == CompetitionStatus.CLOSED;
            List<FilaRankingVista> filas = new ArrayList<>();
            if (publicado) {
                List<RankingRow> ranking = evaluaciones.ranking(concurso);
                for (int i = 0; i < ranking.size(); i++) {
                    filas.add(Vistas.filaRanking(ranking.get(i)));
                }
            }
            resultados.add(new ResultadoConcurso(Vistas.concurso(concurso), publicado, filas, misProyectos));
        });
        return resultados;
    }

    /** 0 Inscrito · 1 Validado (ya tiene jurados) · 2 En evaluación · 3 Resultado (concurso cerrado). */
    private int etapaDe(Submission proyecto) {
        if (proyecto.getCompetition().getStatus() == CompetitionStatus.CLOSED) {
            return 3;
        }
        if (!"Inscrito".equals(evaluaciones.projectState(proyecto))) {
            return 2;
        }
        return concursos.assignmentsOf(proyecto).isEmpty() ? 0 : 1;
    }
}

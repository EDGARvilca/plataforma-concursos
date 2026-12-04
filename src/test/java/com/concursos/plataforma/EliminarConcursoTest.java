package com.concursos.plataforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.InvitacionConcurso;
import com.concursos.plataforma.repository.CategoryRepository;
import com.concursos.plataforma.repository.CompetitionRepository;
import com.concursos.plataforma.repository.InvitacionConcursoRepository;
import com.concursos.plataforma.repository.RegistroAuditoriaRepository;
import com.concursos.plataforma.repository.RubricCriterionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Eliminar un concurso creado por error: solo borradores vacíos y escribiendo su nombre. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:eliminar;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@WithMockUser(username = "admin@demo.pe", roles = "ADMIN")
class EliminarConcursoTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private CompetitionRepository concursos;
    @Autowired private CategoryRepository categorias;
    @Autowired private RubricCriterionRepository criterios;
    @Autowired private InvitacionConcursoRepository invitaciones;
    @Autowired private RegistroAuditoriaRepository historial;

    private long crearBorrador(String nombre) throws Exception {
        String respuesta = mvc.perform(post("/api/concursos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + nombre + "\",\"estado\":\"DRAFT\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(respuesta).get("id").asLong();
        mvc.perform(post("/api/concursos/" + id + "/categorias").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"General\",\"descripcion\":\"\",\"activa\":true}")).andExpect(status().isOk());
        mvc.perform(post("/api/concursos/" + id + "/rubrica").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Creatividad\",\"descripcion\":\"\",\"puntajeMaximo\":20,\"peso\":100}")).andExpect(status().isOk());
        return id;
    }

    private String confirmacion(String nombre) {
        return "{\"confirmacion\":\"" + nombre + "\"}";
    }

    @Test
    void unBorradorVacioSeEliminaConTodoLoSuyo() throws Exception {
        long id = crearBorrador("Concurso creado por error");
        Competition concurso = concursos.findById(id).orElseThrow();
        // Un código viejo que quedó de cuando estuvo abierto
        InvitacionConcurso codigo = new InvitacionConcurso();
        codigo.setConcurso(concurso);
        codigo.setCodigo("ZZZZ-9999");
        codigo.setActiva(false);
        codigo.setCreadaEn(LocalDateTime.now());
        invitaciones.save(codigo);

        mvc.perform(delete("/api/concursos/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(confirmacion("  concurso CREADO por error "))).andExpect(status().isNoContent());

        assertThat(concursos.findById(id)).isEmpty();
        assertThat(categorias.findAll()).noneMatch(c -> c.getCompetition().getId().equals(id));
        assertThat(criterios.findAll()).noneMatch(c -> c.getCompetition().getId().equals(id));
        assertThat(invitaciones.findByCodigo("ZZZZ-9999")).isEmpty();
        assertThat(historial.findAll()).anyMatch(r -> "Concurso eliminado".equals(r.getAccion())
                && "Concurso creado por error".equals(r.getDetalle()));
    }

    @Test
    void sinEscribirBienElNombreNoSeElimina() throws Exception {
        long id = crearBorrador("Feria de prueba");
        mvc.perform(delete("/api/concursos/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(confirmacion("Feria"))).andExpect(status().isBadRequest());
        assertThat(concursos.findById(id)).isPresent();
    }

    @Test
    void unConcursoQueYaNoEsBorradorNoSeElimina() throws Exception {
        long id = crearBorrador("Olimpiada abierta");
        mvc.perform(put("/api/concursos/" + id + "/estado").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"OPEN\"}")).andExpect(status().isOk());
        mvc.perform(delete("/api/concursos/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(confirmacion("Olimpiada abierta"))).andExpect(status().isBadRequest());
        assertThat(concursos.findById(id)).isPresent();
    }

    @Test
    void unBorradorConProyectosNoSeElimina() throws Exception {
        long id = crearBorrador("Concurso con proyecto");
        mvc.perform(post("/api/proyectos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"concursoId\":" + id + ",\"titulo\":\"Proyecto\",\"integrantes\":[\"Ana Pérez\"]}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/concursos/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(confirmacion("Concurso con proyecto"))).andExpect(status().isBadRequest());
        assertThat(concursos.findById(id)).isPresent();
    }

    @Test
    @WithMockUser(username = "jurado@demo.pe", roles = "JUDGE")
    void unJuradoNoPuedeEliminarConcursos() throws Exception {
        mvc.perform(delete("/api/concursos/1").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(confirmacion("x"))).andExpect(status().isForbidden());
    }
}

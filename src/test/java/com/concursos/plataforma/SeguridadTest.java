package com.concursos.plataforma;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Quién puede entrar a qué: sin sesión, cada rol fuera de su zona, y las rutas públicas. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:seguridad;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class SeguridadTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void sinSesionLaApiPideIniciarSesion() throws Exception {
        mvc.perform(get("/api/concursos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/jurado/asignaciones")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/participante/inicio")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "participante@demo.pe", roles = "PARTICIPANT")
    void unParticipanteNoEntraALaGestionNiAlJurado() throws Exception {
        mvc.perform(get("/api/concursos")).andExpect(status().isForbidden());
        mvc.perform(get("/api/administracion/usuarios")).andExpect(status().isForbidden());
        mvc.perform(get("/api/jurado/asignaciones")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "jurado@demo.pe", roles = "JUDGE")
    void unJuradoNoCambiaFasesNiVeHistorial() throws Exception {
        mvc.perform(put("/api/concursos/1/estado").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"CLOSED\"}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/concursos/1/historial")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "organizador@demo.pe", roles = "ORGANIZER")
    void unOrganizadorNoAdministraUsuariosNiAbreLaConsolaDeBase() throws Exception {
        mvc.perform(get("/api/administracion/usuarios")).andExpect(status().isForbidden());
        mvc.perform(post("/api/administracion/usuarios/invitar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"X Y Z\",\"correo\":\"x@y.pe\",\"rol\":\"ADMIN\"}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/administracion/historial")).andExpect(status().isForbidden());
        mvc.perform(get("/h2-console")).andExpect(status().isForbidden());
    }

    @Test
    void sinTokenCsrfNoSeAceptanCambios() throws Exception {
        mvc.perform(post("/api/autenticacion/iniciar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"admin@demo.pe\",\"clave\":\"Admin123*\"}")).andExpect(status().isForbidden());
    }

    @Test
    void lasRutasPublicasRespondenSinSesion() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/api/autenticacion/configuracion")).andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentasDemo").value(true));
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        // El enlace de activación es público; con un token inventado responde que no es válido (400), no 401
        mvc.perform(get("/api/autenticacion/activacion").param("token", "inventado")).andExpect(status().isBadRequest());
    }
}

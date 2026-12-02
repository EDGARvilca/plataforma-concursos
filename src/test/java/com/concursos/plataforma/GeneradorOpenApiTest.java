package com.concursos.plataforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Genera el contrato OpenAPI de la API a partir de los controladores reales y lo deja en documentacion/api/.
 * Si alguien cambia un endpoint, este archivo cambia también y se ve en el commit.
 * springdoc solo existe en las pruebas: la app publicada no expone /v3/api-docs.
 */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:openapi;DB_CLOSE_DELAY=-1",
        "springdoc.writer-with-default-pretty-printer=true", "springdoc.writer-with-order-by-keys=true"})
@AutoConfigureMockMvc
class GeneradorOpenApiTest {

    @Autowired
    private MockMvc mvc;

    @TestConfiguration
    static class DatosDeLaApi {
        @Bean
        OpenAPI apiEvaluaConcursos() {
            return new OpenAPI()
                    .info(new Info().title("API de Evalúa Concursos").version("1.0.0")
                            .description("API REST de la plataforma de gestión y evaluación de concursos. "
                                    + "Usa sesión con cookie (JSESSIONID) y protección CSRF: las peticiones que cambian datos "
                                    + "deben enviar la cabecera X-XSRF-TOKEN con el valor de la cookie XSRF-TOKEN."))
                    .servers(List.of(new Server().url("https://concursos.cov.com.pe").description("Producción"),
                            new Server().url("http://localhost:8080").description("Desarrollo local")))
                    .components(new Components()
                            .addSecuritySchemes("sesion", new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                    .in(SecurityScheme.In.COOKIE).name("JSESSIONID"))
                            .addSecuritySchemes("csrf", new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                    .in(SecurityScheme.In.HEADER).name("X-XSRF-TOKEN")))
                    .addSecurityItem(new SecurityRequirement().addList("sesion").addList("csrf"));
        }
    }

    @Test
    void generaElContratoDeLaApi() throws Exception {
        String json = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String yaml = mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(json).contains("/api/concursos").contains("/api/jurado");

        Path carpeta = Path.of("documentacion", "api");
        Files.createDirectories(carpeta);
        Files.writeString(carpeta.resolve("openapi.json"), json, StandardCharsets.UTF_8);
        Files.writeString(carpeta.resolve("openapi.yaml"), yaml, StandardCharsets.UTF_8);
    }
}

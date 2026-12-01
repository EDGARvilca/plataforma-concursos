package com.concursos.plataforma.service.correo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Revisa que el pedido a Brevo vaya bien armado, usando un servidor falso en mi propia compu. */
class EnvioBrevoTest {

    private HttpServer servidor;
    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private final AtomicReference<String> clave = new AtomicReference<>();

    private URI levantar(int estado) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v3/smtp/email", intercambio -> {
            clave.set(intercambio.getRequestHeaders().getFirst("api-key"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] respuesta = "{\"messageId\":\"<1@brevo>\"}".getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estado, respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        servidor.start();
        return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/v3/smtp/email");
    }

    @AfterEach
    void apagar() {
        if (servidor != null) servidor.stop(0);
    }

    @Test
    void mandaLaClaveYElCorreoComoLoPideBrevo() throws Exception {
        EnvioBrevo brevo = new EnvioBrevo("clave-secreta", "no-responder@midominio.pe", "Evalúa Concursos", levantar(201));

        brevo.enviar("ana@correo.pe", "Confirma tu correo", "Hola, Ana");

        assertThat(clave.get()).isEqualTo("clave-secreta");
        JsonNode json = new ObjectMapper().readTree(cuerpo.get());
        assertThat(json.at("/sender/email").asText()).isEqualTo("no-responder@midominio.pe");
        assertThat(json.at("/sender/name").asText()).isEqualTo("Evalúa Concursos");
        assertThat(json.at("/to/0/email").asText()).isEqualTo("ana@correo.pe");
        assertThat(json.at("/subject").asText()).isEqualTo("Confirma tu correo");
        assertThat(json.at("/textContent").asText()).isEqualTo("Hola, Ana");
    }

    @Test
    void siBrevoRechazaElCorreoLoAvisa() throws Exception {
        EnvioBrevo brevo = new EnvioBrevo("clave-mala", "no-responder@midominio.pe", "Evalúa Concursos", levantar(401));

        assertThatThrownBy(() -> brevo.enviar("ana@correo.pe", "Asunto", "Texto")).hasMessageContaining("401");
    }
}

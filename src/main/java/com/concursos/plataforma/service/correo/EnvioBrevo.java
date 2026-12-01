package com.concursos.plataforma.service.correo;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Envía un correo con la API de Brevo (por HTTPS). Lo uso porque el plan gratuito de Render bloquea
 * los puertos de SMTP (25, 465 y 587), pero sí deja salir por HTTPS (443).
 * Documentación: https://developers.brevo.com/reference/sendtransacemail
 */
public class EnvioBrevo {

    static final URI DIRECCION = URI.create("https://api.brevo.com/v3/smtp/email");

    private final String clave;
    private final String remitente;
    private final String nombreRemitente;
    private final URI direccion;
    private final HttpClient cliente;
    private final ObjectMapper json = new ObjectMapper();

    public EnvioBrevo(String clave, String remitente, String nombreRemitente) {
        this(clave, remitente, nombreRemitente, DIRECCION);
    }

    /** Para las pruebas: permite apuntar a un servidor falso. */
    EnvioBrevo(String clave, String remitente, String nombreRemitente, URI direccion) {
        this.clave = clave;
        this.remitente = remitente;
        this.nombreRemitente = nombreRemitente;
        this.direccion = direccion;
        this.cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    /** Lanza IOException si Brevo no acepta el correo (clave mala, remitente sin verificar, límite diario, etc.). */
    public void enviar(String para, String asunto, String texto) throws IOException, InterruptedException {
        String cuerpo = json.writeValueAsString(Map.of(
                "sender", Map.of("name", nombreRemitente, "email", remitente),
                "to", List.of(Map.of("email", para)),
                "subject", asunto,
                "textContent", texto));
        HttpRequest pedido = HttpRequest.newBuilder(direccion)
                .timeout(Duration.ofSeconds(20))
                .header("api-key", clave)
                .header("accept", "application/json")
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
        HttpResponse<String> respuesta = cliente.send(pedido, HttpResponse.BodyHandlers.ofString());
        if (respuesta.statusCode() / 100 != 2) {
            throw new IOException("Brevo respondió " + respuesta.statusCode() + ": " + respuesta.body());
        }
    }
}

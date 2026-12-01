package com.concursos.plataforma.service;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Envía los correos de la plataforma (confirmar cuenta, recuperar contraseña).
 *
 * Si todavía no hay servidor de correo configurado (spring.mail.host + app.correo.remitente),
 * el correo se escribe en la consola del servidor. Así puedo probar todo en mi compu sin Zoho;
 * en producción basta con poner esas variables y empieza a salir de verdad.
 *
 * Los correos salen por una cola en segundo plano, de uno en uno: si el administrador importa
 * 200 jurados, la pantalla responde al instante y el servidor de correo no recibe todo de golpe.
 */
@Service
public class ServicioCorreo {

    private static final Logger registro = LoggerFactory.getLogger(ServicioCorreo.class);

    private final ObjectProvider<JavaMailSender> cartero;
    private final String remitente;
    private final String urlPublica;
    private final ExecutorService cola = Executors.newSingleThreadExecutor(tarea -> {
        Thread hilo = new Thread(tarea, "cola-de-correos");
        hilo.setDaemon(true);
        return hilo;
    });

    public ServicioCorreo(ObjectProvider<JavaMailSender> cartero,
                          @Value("${app.correo.remitente:}") String remitente,
                          @Value("${app.url-publica:http://localhost:8080}") String urlPublica) {
        this.cartero = cartero;
        this.remitente = remitente;
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
    }

    /** Arma un enlace completo hacia una pantalla del frontend, por ejemplo "/confirmar-correo?token=...". */
    public String enlace(String ruta) {
        return urlPublica + ruta;
    }

    /**
     * Si estamos dentro de una transacción, el correo sale recién cuando se guardó todo en la base.
     * Así no mando un enlace de una cuenta que al final no se creó, y no tengo filas bloqueadas
     * mientras espero al servidor de correo.
     */
    public void enviar(String para, String asunto, String texto) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cola.execute(() -> enviarAhora(para, asunto, texto));
                }
            });
        } else {
            cola.execute(() -> enviarAhora(para, asunto, texto));
        }
    }

    /** Al apagar la app espero un poco a que salgan los correos que quedaron en la cola. */
    @PreDestroy
    void cerrar() throws InterruptedException {
        cola.shutdown();
        cola.awaitTermination(30, TimeUnit.SECONDS);
    }

    private void enviarAhora(String para, String asunto, String texto) {
        JavaMailSender servidor = cartero.getIfAvailable();
        if (servidor == null || remitente.isBlank()) {
            registro.info("""

                    ===== Correo (no hay servidor de correo configurado, lo muestro aquí) =====
                    Para:   {}
                    Asunto: {}

                    {}
                    ============================================================================""", para, asunto, texto);
            return;
        }
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(para);
        mensaje.setSubject(asunto);
        mensaje.setText(texto);
        try {
            servidor.send(mensaje);
        } catch (MailException fallo) {
            // No tumbo el registro por un problema del correo: la persona puede pedir que se reenvíe
            registro.error("No se pudo enviar el correo a {}", para, fallo);
        }
    }
}

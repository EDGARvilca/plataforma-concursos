package com.concursos.plataforma.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Pone un tope de intentos por ventana de tiempo, por ejemplo "10 inicios de sesión por minuto desde la misma IP".
 * Sirve para frenar a quien prueba contraseñas o códigos al azar.
 *
 * Lo guardo en memoria porque la app corre en un solo servidor; si algún día hay varios,
 * esto tendría que pasar a algo compartido como Redis.
 */
@Component
public class LimitadorIntentos {

    /** Se lanza cuando alguien se pasó del tope; el manejador de errores responde 429. */
    public static class DemasiadosIntentos extends RuntimeException {
        public DemasiadosIntentos() {
            super("Hiciste demasiados intentos seguidos. Espera unos minutos y vuelve a probar.");
        }
    }

    private static final int LIMPIAR_DESDE = 10_000;

    private final Map<String, Deque<Instant>> intentos = new ConcurrentHashMap<>();
    private final Clock reloj;

    public LimitadorIntentos(Clock reloj) {
        this.reloj = reloj;
    }

    /** Registra un intento para la clave; si ya hubo `maximo` dentro de la ventana, lo rechaza. */
    public void exigir(String clave, int maximo, Duration ventana) {
        Instant ahora = reloj.instant();
        Instant desde = ahora.minus(ventana);
        Deque<Instant> lista = intentos.computeIfAbsent(clave, k -> new ArrayDeque<>());
        synchronized (lista) {
            while (!lista.isEmpty() && lista.peekFirst().isBefore(desde)) {
                lista.pollFirst();
            }
            if (lista.size() >= maximo) {
                throw new DemasiadosIntentos();
            }
            lista.addLast(ahora);
        }
        if (intentos.size() > LIMPIAR_DESDE) {
            limpiar(ahora.minus(Duration.ofHours(1)));
        }
    }

    /** Borra las claves que no tienen intentos recientes, para que el mapa no crezca sin fin. */
    private void limpiar(Instant antesDe) {
        intentos.entrySet().removeIf(entrada -> {
            synchronized (entrada.getValue()) {
                Instant ultimo = entrada.getValue().peekLast();
                return ultimo == null || ultimo.isBefore(antesDe);
            }
        });
    }
}

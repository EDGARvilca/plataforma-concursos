package com.concursos.plataforma.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LimitadorIntentosTest {

    /** Reloj que puedo adelantar a mano dentro de la prueba. */
    static final class RelojManual extends Clock {
        private Instant ahora = Instant.parse("2026-11-15T15:00:00Z");

        void adelantar(Duration tiempo) { ahora = ahora.plus(tiempo); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    @Test
    void frenaAlPasarElTopeYVuelveADejarPasarAlTerminarLaVentana() {
        RelojManual reloj = new RelojManual();
        LimitadorIntentos limitador = new LimitadorIntentos(reloj);

        for (int i = 0; i < 3; i++) {
            limitador.exigir("ip", 3, Duration.ofMinutes(1));
        }
        assertThatThrownBy(() -> limitador.exigir("ip", 3, Duration.ofMinutes(1)))
                .isInstanceOf(LimitadorIntentos.DemasiadosIntentos.class);

        reloj.adelantar(Duration.ofSeconds(61));
        assertThatCode(() -> limitador.exigir("ip", 3, Duration.ofMinutes(1))).doesNotThrowAnyException();
    }

    @Test
    void cadaClaveTieneSuPropioConteo() {
        LimitadorIntentos limitador = new LimitadorIntentos(new RelojManual());

        limitador.exigir("ana", 1, Duration.ofMinutes(1));
        assertThatCode(() -> limitador.exigir("beto", 1, Duration.ofMinutes(1))).doesNotThrowAnyException();
    }
}

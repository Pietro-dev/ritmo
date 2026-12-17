package app.ritmo.aplicacaoritmo.infra.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertThrows;

class RevelacaoEmailRateLimiterTest {
    @Test
    void limitaCadaAdministradorEReiniciaAposUmMinuto() {
        var clock = new Relogio();
        var limiter = new RevelacaoEmailRateLimiter(clock);

        for (int i = 0; i < 10; i++) {
            limiter.verificar(1L);
        }
        assertThrows(RevelacaoEmailRateLimiter.LimiteAtingidoException.class, () -> limiter.verificar(1L));
        limiter.verificar(2L);
        clock.agora = clock.agora.plus(Duration.ofMinutes(1));
        limiter.verificar(1L);
    }

    @Test
    void naoAceitaAdministradorSemIdentificador() {
        assertThrows(IllegalArgumentException.class,
                () -> new RevelacaoEmailRateLimiter(Clock.systemUTC()).verificar(null));
    }

    private static class Relogio extends Clock {
        private Instant agora = Instant.parse("2026-01-01T12:00:00Z");

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return Clock.fixed(agora, zone);
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}

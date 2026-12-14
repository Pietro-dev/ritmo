package app.ritmo.aplicacaoritmo.infra.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuditoriaRateLimiterTest {
    @Test
    void permiteDezConsultasPorMinutoPorAdministrador() {
        var limiter = new AuditoriaRateLimiter(
                Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC)
        );

        for (int i = 0; i < 10; i++) {
            limiter.verificar("admin@example.com");
        }

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                () -> limiter.verificar("admin@example.com")
        );
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, excecao.getStatusCode());
    }

    @Test
    void contabilizaAdministradoresSeparadamente() {
        var limiter = new AuditoriaRateLimiter(
                Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC)
        );

        for (int i = 0; i < 10; i++) {
            limiter.verificar("admin-a@example.com");
        }
        limiter.verificar("admin-b@example.com");
    }
}

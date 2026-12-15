package app.ritmo.aplicacaoritmo.infra.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicFormRateLimitFilterTest {
    @Test
    void limitaReenvioDeConfirmacaoPorIp() {
        var filtro = new PublicFormRateLimitFilter(Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC));
        var request = new MockHttpServletRequest("POST", "/reenviar-confirmacao");
        request.setServletPath("/reenviar-confirmacao");

        assertFalse(filtro.shouldNotFilter(request));
        request.setMethod("GET");
        assertTrue(filtro.shouldNotFilter(request));
    }

    @Test
    void bloqueiaAposOLimiteEMantemClientesIndependentes() {
        var filtro = new PublicFormRateLimitFilter(Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC));

        for (int i = 0; i < PublicFormRateLimitFilter.LIMITE; i++) {
            assertTrue(filtro.permitir("1.1.1.1|/login"));
        }
        assertFalse(filtro.permitir("1.1.1.1|/login"));
        assertTrue(filtro.permitir("2.2.2.2|/login"));
    }
}

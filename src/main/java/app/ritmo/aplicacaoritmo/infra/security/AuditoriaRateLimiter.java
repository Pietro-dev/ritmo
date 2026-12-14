package app.ritmo.aplicacaoritmo.infra.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuditoriaRateLimiter {
    private static final int LIMITE = 10;
    private static final Duration JANELA = Duration.ofMinutes(1);

    private final ConcurrentHashMap<String, Janela> buscas = new ConcurrentHashMap<>();
    private final Clock clock;

    public AuditoriaRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public void verificar(String administrador) {
        Instant agora = clock.instant();
        buscas.entrySet().removeIf(entry ->
                !entry.getValue().inicio().plus(JANELA).isAfter(agora));
        Janela janela = buscas.compute(administrador, (chave, atual) -> {
            if (atual == null || !atual.inicio().plus(JANELA).isAfter(agora)) {
                return new Janela(agora, 1);
            }
            if (atual.quantidade() >= LIMITE) {
                return new Janela(atual.inicio(), LIMITE + 1);
            }
            return new Janela(atual.inicio(), atual.quantidade() + 1);
        });
        if (janela.quantidade() > LIMITE) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Limite de consultas atingido.");
        }
    }

    private record Janela(Instant inicio, int quantidade) {
    }
}

package app.ritmo.aplicacaoritmo.infra.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RevelacaoEmailRateLimiter {
    private static final int LIMITE = 10;
    private static final Duration JANELA = Duration.ofMinutes(1);

    private final ConcurrentHashMap<Long, Janela> janelas = new ConcurrentHashMap<>();
    private final Clock clock;

    public RevelacaoEmailRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public void verificar(Long administradorId) {
        if (administradorId == null) {
            throw new IllegalArgumentException("O identificador do administrador é obrigatório.");
        }
        Instant agora = clock.instant();
        janelas.entrySet().removeIf(entry -> !entry.getValue().inicio().plus(JANELA).isAfter(agora));
        Janela janela = janelas.compute(administradorId, (id, atual) -> {
            if (atual == null || !atual.inicio().plus(JANELA).isAfter(agora)) {
                return new Janela(agora, 1);
            }
            return new Janela(atual.inicio(), Math.min(atual.quantidade() + 1, LIMITE + 1));
        });
        if (janela.quantidade() > LIMITE) {
            throw new LimiteAtingidoException();
        }
    }

    public static class LimiteAtingidoException extends RuntimeException {
        public LimiteAtingidoException() {
            super("Limite de revelações atingido. Aguarde um minuto.");
        }
    }

    private record Janela(Instant inicio, int quantidade) {
    }
}

package app.ritmo.aplicacaoritmo.infra.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// Limita tentativas de POST nos formulários públicos sensíveis, por IP.
@Component
public class PublicFormRateLimitFilter extends OncePerRequestFilter {
    static final int LIMITE = 10;
    static final Duration JANELA = Duration.ofMinutes(1);
    private static final Set<String> CAMINHOS = Set.of(
            "/login", "/cadastro/triagem", "/cadastro/dados", "/recuperar-senha",
            "/redefinir-senha", "/autorizar-cadastro", "/confirmar-email", "/reenviar-confirmacao"
    );

    private final ConcurrentHashMap<String, Janela> janelas = new ConcurrentHashMap<>();
    private final Clock clock;

    public PublicFormRateLimitFilter(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !CAMINHOS.contains(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain
    ) throws ServletException, IOException {
        if (!permitir(request.getRemoteAddr() + "|" + request.getServletPath())) {
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(JANELA.toSeconds()));
            response.setContentType("text/plain;charset=UTF-8");
            response.getOutputStream().write(
                    "Muitas tentativas. Aguarde um minuto e tente novamente.".getBytes(StandardCharsets.UTF_8));
            return;
        }
        chain.doFilter(request, response);
    }

    boolean permitir(String chaveCliente) {
        Instant agora = clock.instant();
        janelas.entrySet().removeIf(e -> !e.getValue().inicio().plus(JANELA).isAfter(agora));
        Janela janela = janelas.compute(chaveCliente, (chave, atual) -> {
            if (atual == null || !atual.inicio().plus(JANELA).isAfter(agora)) {
                return new Janela(agora, 1);
            }
            return new Janela(atual.inicio(), Math.min(atual.quantidade() + 1, LIMITE + 1));
        });
        return janela.quantidade() <= LIMITE;
    }

    private record Janela(Instant inicio, int quantidade) {
    }
}

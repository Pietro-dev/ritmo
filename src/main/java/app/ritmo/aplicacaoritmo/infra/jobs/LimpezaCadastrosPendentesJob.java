package app.ritmo.aplicacaoritmo.infra.jobs;

import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.repositories.TokenVerificacaoRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import app.ritmo.aplicacaoritmo.services.AuditoriaService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class LimpezaCadastrosPendentesJob {
    private final TokenVerificacaoRepository tokenRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final Clock clock;

    @Scheduled(cron = "0 0 4 * * *")
    @Transactional
    public void removerCadastrosPendentesExpirados() {
        LocalDateTime agora = LocalDateTime.now(clock);
        var tokensExpirados = tokenRepository
                .findByFinalidadeAndExpiresAtBeforeAndUsuarioIdIsNotNull("VALIDAR_EMAIL", agora);
        int cadastrosRemovidos = 0;
        for (var token : tokensExpirados) {
            var usuario = usuarioRepository.buscarPorIdComBloqueio(token.getUsuarioId());
            if (usuario.isPresent()
                    && usuario.get().getStatus() == StatusCadastro.PENDENTE_VERIFICACAO_EMAIL
                    && !tokenRepository.existsByUsuarioIdAndFinalidadeAndExpiresAtAfter(
                            token.getUsuarioId(), "VALIDAR_EMAIL", agora)) {
                auditoriaService.anonimizarUsuario(usuario.get());
                usuarioRepository.delete(usuario.get());
                cadastrosRemovidos++;
            }
        }
        int tokensRemovidos = tokenRepository.deleteByExpiresAtBefore(agora);
        log.info(
                "Limpeza diária concluída: {} token(s) expirado(s) removido(s) e {} cadastro(s) pendente(s) excluído(s).",
                tokensRemovidos,
                cadastrosRemovidos
        );
    }
}

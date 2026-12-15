package app.ritmo.aplicacaoritmo.infra.jobs;

import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.domain.TokenVerificacao;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.repositories.TokenVerificacaoRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import app.ritmo.aplicacaoritmo.services.AuditoriaService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LimpezaCadastrosPendentesJobTest {
    private final TokenVerificacaoRepository tokens = mock(TokenVerificacaoRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final AuditoriaService auditoriaService = mock(AuditoriaService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);
    private final LocalDateTime agora = LocalDateTime.now(clock);
    private final LimpezaCadastrosPendentesJob job =
            new LimpezaCadastrosPendentesJob(tokens, usuarios, auditoriaService, clock);

    @Test
    void preservaContaQuandoHaOutroLinkValido() {
        Usuario usuario = prepararContaPendente();
        when(tokens.existsByUsuarioIdAndFinalidadeAndExpiresAtAfter(42L, "VALIDAR_EMAIL", agora))
                .thenReturn(true);

        job.removerCadastrosPendentesExpirados();

        verify(usuarios, never()).delete(usuario);
        verify(auditoriaService, never()).anonimizarUsuario(usuario);
        verify(tokens).deleteByExpiresAtBefore(agora);
    }

    @Test
    void removeContaPendenteSemLinkValido() {
        Usuario usuario = prepararContaPendente();

        job.removerCadastrosPendentesExpirados();

        var ordem = org.mockito.Mockito.inOrder(auditoriaService, usuarios);
        ordem.verify(auditoriaService).anonimizarUsuario(usuario);
        ordem.verify(usuarios).delete(usuario);
    }

    @Test
    void preservaContaAtivaComTokenExpirado() {
        Usuario usuario = prepararContaPendente();
        usuario.setStatus(StatusCadastro.ATIVO);

        job.removerCadastrosPendentesExpirados();

        verify(usuarios, never()).delete(usuario);
    }

    private Usuario prepararContaPendente() {
        var usuario = new Usuario("Estudante", "estudante@example.com", "hash", Role.ROLE_ESTUDANTE,
                StatusCadastro.PENDENTE_VERIFICACAO_EMAIL, agora);
        usuario.setId(42L);
        var expirado = new TokenVerificacao(UUID.randomUUID(), "hash", "VALIDAR_EMAIL", 42L, agora.minusMinutes(1));
        when(tokens.findByFinalidadeAndExpiresAtBeforeAndUsuarioIdIsNotNull("VALIDAR_EMAIL", agora))
                .thenReturn(List.of(expirado));
        when(usuarios.buscarPorIdComBloqueio(42L)).thenReturn(Optional.of(usuario));
        return usuario;
    }
}

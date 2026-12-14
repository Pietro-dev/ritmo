package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.domain.TokenVerificacao;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.RedefinirSenhaDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.EmailHash;
import app.ritmo.aplicacaoritmo.infra.security.TokenDigest;
import app.ritmo.aplicacaoritmo.repositories.TokenVerificacaoRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerificacaoContaServiceTest {
    private static final String EMAIL = "estudante@example.com";
    private static final String TOKEN_VALUE = "token-valido";
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 1, 1, 12, 0);

    private UsuarioRepository usuarioRepository;
    private TokenVerificacaoRepository tokenRepository;
    private PasswordEncoder passwordEncoder;
    private EmailService emailService;
    private AuditoriaService auditoriaService;
    private VerificacaoContaService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioRepository.class);
        tokenRepository = mock(TokenVerificacaoRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        emailService = mock(EmailService.class);
        auditoriaService = mock(AuditoriaService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);
        service = new VerificacaoContaService(
                usuarioRepository, tokenRepository, passwordEncoder, emailService, auditoriaService, clock
        );
        ReflectionTestUtils.setField(service, "publicBaseUrl", "https://ritmo.example.com");
        usuario = new Usuario(EMAIL, EMAIL, "senha-hash", Role.ROLE_ESTUDANTE,
                StatusCadastro.PENDENTE_VERIFICACAO_EMAIL, AGORA.minusDays(1));
        usuario.setId(42L);
    }

    @Test
    void confirmaEmailEAtivaCadastroPendente() {
        TokenVerificacao token = token("VALIDAR_EMAIL");
        when(tokenRepository.buscarValidoParaConsumo(TokenDigest.of(TOKEN_VALUE), "VALIDAR_EMAIL", AGORA))
                .thenReturn(Optional.of(token));
        when(usuarioRepository.findById(42L)).thenReturn(Optional.of(usuario));

        service.confirmarEmail(TOKEN_VALUE);

        assertEquals(StatusCadastro.ATIVO, usuario.getStatus());
        assertEquals(AGORA, usuario.getEmailVerificadoEm());
        assertEquals(AGORA, token.getConsumedAt());
        verify(auditoriaService).registrar(EMAIL, AcaoAuditoria.VALIDAR_EMAIL, "Confirmou o endereço de e-mail.");
    }

    @Test
    void solicitaRecuperacaoPorHashEArmazenaTokenDeUmaHora() {
        usuario.setStatus(StatusCadastro.ATIVO);
        when(usuarioRepository.findByEmailHash(EmailHash.of(EMAIL))).thenReturn(Optional.of(usuario));

        service.solicitarRecuperacao(EMAIL);

        verify(tokenRepository).save(any(TokenVerificacao.class));
        verify(emailService).enviar(org.mockito.ArgumentMatchers.eq(EMAIL),
                org.mockito.ArgumentMatchers.eq("Redefinição de senha do Ritmo"),
                org.mockito.ArgumentMatchers.contains("https://ritmo.example.com/redefinir-senha?token="));
        verify(auditoriaService).registrar(EMAIL, AcaoAuditoria.SOLICITAR_RECUPERACAO_SENHA,
                "Solicitou instruções para redefinir a senha.");
    }

    @Test
    void redefineSenhaEConsomeToken() {
        TokenVerificacao token = token("RECUPERAR_SENHA");
        when(tokenRepository.buscarValidoParaConsumo(TokenDigest.of(TOKEN_VALUE), "RECUPERAR_SENHA", AGORA))
                .thenReturn(Optional.of(token));
        when(usuarioRepository.findById(42L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.encode("NovaSenha123!")).thenReturn("nova-hash");

        service.redefinirSenha(new RedefinirSenhaDTO(TOKEN_VALUE, "NovaSenha123!", "NovaSenha123!"));

        assertEquals("nova-hash", usuario.getSenha());
        assertEquals(AGORA, token.getConsumedAt());
        verify(auditoriaService).registrar(EMAIL, AcaoAuditoria.REDEFINIR_SENHA,
                "Redefiniu a senha por link de recuperação enviado por e-mail.");
    }

    @Test
    void rejeitaRedefinicaoComTokenInvalidoSemRegistrarAlteracao() {
        when(tokenRepository.buscarValidoParaConsumo(TokenDigest.of(TOKEN_VALUE), "RECUPERAR_SENHA", AGORA))
                .thenReturn(Optional.empty());

        assertThrows(NegocioException.class,
                () -> service.redefinirSenha(new RedefinirSenhaDTO(TOKEN_VALUE, "NovaSenha123!", "NovaSenha123!")));

        assertEquals("senha-hash", usuario.getSenha());
        verify(auditoriaService, never()).registrar(any(), any(), any());
    }

    @Test
    void rejeitaTokenAusenteAntesDeConsultarRepositorio() {
        assertThrows(NegocioException.class,
                () -> service.confirmarEmail(" "));

        verify(tokenRepository, never()).buscarValidoParaConsumo(any(), any(), any());
    }

    private TokenVerificacao token(String finalidade) {
        return new TokenVerificacao(UUID.randomUUID(), TokenDigest.of(TOKEN_VALUE), finalidade, 42L, AGORA.plusHours(1));
    }
}

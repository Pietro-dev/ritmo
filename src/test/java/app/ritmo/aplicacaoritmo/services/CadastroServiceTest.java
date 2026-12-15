package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.dto.UsuarioInputDTO;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.domain.TokenVerificacao;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.TokenDigest;
import app.ritmo.aplicacaoritmo.infra.security.EmailHash;
import app.ritmo.aplicacaoritmo.repositories.TokenVerificacaoRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

class CadastroServiceTest {
    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final TokenVerificacaoRepository tokenRepository = mock(TokenVerificacaoRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final EmailService emailService = mock(EmailService.class);
    private final CadastroParentalTokenService tokenService = mock(CadastroParentalTokenService.class);
    private final CadastroService service = new CadastroService(
            usuarioRepository, tokenRepository, passwordEncoder,
            emailService, tokenService, mock(AuditoriaService.class),
            Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void rejeitaEmailsIguaisMesmoComEspacosELetrasMaiusculas() {
        UsuarioInputDTO dto = new UsuarioInputDTO("Estudante", " estudante@example.com ",
                "Senha123!", "ESTUDANTE@example.com", false);

        NegocioException erro = assertThrows(NegocioException.class, () -> service.iniciarCadastroParental(dto));

        assertEquals("O e-mail do responsável deve ser diferente do e-mail do estudante.", erro.getMessage());
        verify(passwordEncoder, never()).encode(any());
        verify(tokenService, never()).emitir(any(), any());
        verify(emailService, never()).enviar(any(), any(), any());
    }

    @Test
    void enviaAutorizacaoQuandoEmailsSaoDiferentes() {
        UsuarioInputDTO dto = new UsuarioInputDTO("Estudante", "estudante@example.com",
                "Senha123!", "responsavel@example.com", false);
        ReflectionTestUtils.setField(service, "publicBaseUrl", "https://ritmo.example.com");
        when(passwordEncoder.encode(dto.senha())).thenReturn("hash");
        when(tokenService.emitir(dto, "hash")).thenReturn(
                new CadastroParentalTokenService.TokenEmitido("token", UUID.randomUUID(), Instant.now()));

        service.iniciarCadastroParental(dto);

        verify(emailService).enviar(eq("responsavel@example.com"), eq("Autorização de cadastro no Ritmo"),
                contains("https://ritmo.example.com/autorizar-cadastro?token=token"));
        verify(emailService).enviar(eq("responsavel@example.com"), eq("Autorização de cadastro no Ritmo"),
                contains("expira em 30 minutos"));
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void naoCriaContaComAutorizacaoExpirada() {
        var dados = new CadastroParentalTokenService.DadosCadastro("Estudante", "estudante@example.com",
                "hash", "responsavel@example.com", UUID.randomUUID(),
                Instant.parse("2026-01-01T11:59:59Z").getEpochSecond());

        assertThrows(NegocioException.class, () -> service.concluirAutorizacaoParental(dados, null));
        verify(usuarioRepository, never()).save(any(Usuario.class));
        verify(tokenRepository, never()).save(any(TokenVerificacao.class));
        verify(emailService, never()).enviar(any(), any(), any());
    }

    @Test
    void autorizacaoCriaContaPendenteEEnviaConfirmacaoParaCrianca() {
        var dados = new CadastroParentalTokenService.DadosCadastro("Estudante", "estudante@example.com",
                "hash", "responsavel@example.com", UUID.randomUUID(),
                Instant.parse("2026-01-01T12:01:00Z").getEpochSecond());
        ReflectionTestUtils.setField(service, "publicBaseUrl", "https://ritmo.example.com");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(42L);
            return usuario;
        });

        service.concluirAutorizacaoParental(dados, null);

        var usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuarioCaptor.capture());
        Usuario usuario = usuarioCaptor.getValue();
        assertEquals(StatusCadastro.PENDENTE_VERIFICACAO_EMAIL, usuario.getStatus());
        when(usuarioRepository.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));
        assertFalse(new UsuarioAuthService(usuarioRepository).loadUserByUsername(usuario.getEmail()).isEnabled());

        var tokens = ArgumentCaptor.forClass(TokenVerificacao.class);
        verify(tokenRepository, times(2)).save(tokens.capture());
        TokenVerificacao consentimento = tokens.getAllValues().get(0);
        TokenVerificacao confirmacao = tokens.getAllValues().get(1);
        assertEquals("CONSENTIMENTO_PARENTAL", consentimento.getFinalidade());
        assertEquals(dados.jti(), consentimento.getJti());
        assertEquals("VALIDAR_EMAIL", confirmacao.getFinalidade());
        assertEquals(42L, confirmacao.getUsuarioId());
        assertEquals(LocalDateTime.of(2026, 1, 2, 12, 0), confirmacao.getExpiresAt());

        var corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq("estudante@example.com"), eq("Confirme seu e-mail no Ritmo"),
                corpo.capture());
        verify(emailService, never()).enviar(eq("responsavel@example.com"), any(), any());
        String link = "https://ritmo.example.com/confirmar-email?token=";
        assertTrue(corpo.getValue().contains(link));
        assertTrue(corpo.getValue().contains("expira em 24 horas"));
        String tokenValor = corpo.getValue().split("token=")[1].split("\\s")[0];
        assertEquals(TokenDigest.of(tokenValor), confirmacao.getTokenHash());

        Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);
        when(tokenRepository.buscarValidoParaConsumo(TokenDigest.of(tokenValor), "VALIDAR_EMAIL",
                LocalDateTime.now(clock))).thenReturn(Optional.of(confirmacao), Optional.empty());
        when(usuarioRepository.findById(42L)).thenReturn(Optional.of(usuario));
        var verificacao = new VerificacaoContaService(usuarioRepository, tokenRepository, passwordEncoder,
                emailService, mock(AuditoriaService.class), clock);
        verificacao.confirmarEmail(tokenValor);

        assertEquals(StatusCadastro.ATIVO, usuario.getStatus());
        assertEquals(LocalDateTime.now(clock), usuario.getEmailVerificadoEm());
        assertEquals(LocalDateTime.now(clock), confirmacao.getConsumedAt());
        assertTrue(new UsuarioAuthService(usuarioRepository).loadUserByUsername(usuario.getEmail()).isEnabled());
        assertThrows(NegocioException.class, () -> verificacao.confirmarEmail(tokenValor));
    }

    @Test
    void cadastroAdultoContinuaEnviandoConfirmacao() {
        var dto = new UsuarioInputDTO("Estudante", "adulto@example.com", "Senha123!", null, true);
        ReflectionTestUtils.setField(service, "publicBaseUrl", "https://ritmo.example.com");
        when(passwordEncoder.encode(dto.senha())).thenReturn("hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(43L);
            return usuario;
        });

        service.iniciarCadastroAdulto(dto);

        var usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuarioCaptor.capture());
        assertEquals(StatusCadastro.PENDENTE_VERIFICACAO_EMAIL, usuarioCaptor.getValue().getStatus());
        var tokenCaptor = ArgumentCaptor.forClass(TokenVerificacao.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        assertEquals("VALIDAR_EMAIL", tokenCaptor.getValue().getFinalidade());
        assertEquals(43L, tokenCaptor.getValue().getUsuarioId());
        verify(emailService).enviar(eq("adulto@example.com"), eq("Confirme seu e-mail no Ritmo"),
                contains("https://ritmo.example.com/confirmar-email?token="));
    }

    @Test
    void reenviaLinkParaContaPendenteComValidadeDe24Horas() {
        Usuario usuario = usuarioParaReenvio(StatusCadastro.PENDENTE_VERIFICACAO_EMAIL);
        ReflectionTestUtils.setField(service, "publicBaseUrl", "https://ritmo.example.com");

        service.reenviarConfirmacaoEmail(" ESTUDANTE@example.com ");

        var token = ArgumentCaptor.forClass(TokenVerificacao.class);
        verify(tokenRepository).save(token.capture());
        assertEquals(42L, token.getValue().getUsuarioId());
        assertEquals("VALIDAR_EMAIL", token.getValue().getFinalidade());
        assertEquals(LocalDateTime.of(2026, 1, 2, 12, 0), token.getValue().getExpiresAt());
        var corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq(usuario.getEmail()), eq("Confirme seu e-mail no Ritmo"), corpo.capture());
        String valor = corpo.getValue().split("token=")[1].split("\\s")[0];
        assertEquals(TokenDigest.of(valor), token.getValue().getTokenHash());
    }

    @Test
    void impedeReenvioEmMenosDeUmMinuto() {
        usuarioParaReenvio(StatusCadastro.PENDENTE_VERIFICACAO_EMAIL);
        when(tokenRepository.existsByUsuarioIdAndFinalidadeAndExpiresAtAfter(
                42L, "VALIDAR_EMAIL", LocalDateTime.of(2026, 1, 2, 11, 59))).thenReturn(true);

        service.reenviarConfirmacaoEmail("estudante@example.com");

        verify(tokenRepository, never()).save(any(TokenVerificacao.class));
        verify(emailService, never()).enviar(any(), any(), any());
    }

    @Test
    void naoReenviaParaContaAtivaInativaOuInexistente() {
        Usuario usuario = usuarioParaReenvio(StatusCadastro.ATIVO);
        service.reenviarConfirmacaoEmail(usuario.getEmail());
        usuario.setStatus(StatusCadastro.INATIVO);
        service.reenviarConfirmacaoEmail(usuario.getEmail());
        service.reenviarConfirmacaoEmail("inexistente@example.com");
        service.reenviarConfirmacaoEmail("");

        verify(tokenRepository, never()).save(any(TokenVerificacao.class));
        verify(emailService, never()).enviar(any(), any(), any());
    }

    private Usuario usuarioParaReenvio(StatusCadastro status) {
        Usuario usuario = new Usuario("Estudante", "estudante@example.com", "hash",
                app.ritmo.aplicacaoritmo.domain.Role.ROLE_ESTUDANTE, status, LocalDateTime.now());
        usuario.setId(42L);
        when(usuarioRepository.buscarPorEmailHashComBloqueio(EmailHash.of(usuario.getEmail())))
                .thenReturn(Optional.of(usuario));
        return usuario;
    }
}

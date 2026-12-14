package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.dto.UsuarioInputDTO;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.domain.TokenVerificacao;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.repositories.TokenVerificacaoRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CadastroServiceTest {
    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final TokenVerificacaoRepository tokenRepository = mock(TokenVerificacaoRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final EmailService emailService = mock(EmailService.class);
    private final CadastroParentalTokenService tokenService = mock(CadastroParentalTokenService.class);
    private final CadastroService service = new CadastroService(
            usuarioRepository, tokenRepository, passwordEncoder,
            emailService, tokenService, mock(AuditoriaService.class), Clock.systemUTC());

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
                "hash", "responsavel@example.com", UUID.randomUUID(), Instant.now().minusSeconds(1).getEpochSecond());

        assertThrows(NegocioException.class, () -> service.concluirAutorizacaoParental(dados, null));
        verify(usuarioRepository, never()).save(any(Usuario.class));
        verify(tokenRepository, never()).save(any(TokenVerificacao.class));
    }

    @Test
    void criaContaSomenteAoConcluirAutorizacaoValida() {
        var dados = new CadastroParentalTokenService.DadosCadastro("Estudante", "estudante@example.com",
                "hash", "responsavel@example.com", UUID.randomUUID(), Instant.now().plusSeconds(60).getEpochSecond());

        service.concluirAutorizacaoParental(dados, null);

        verify(usuarioRepository).save(any(Usuario.class));
        verify(tokenRepository).save(any(TokenVerificacao.class));
    }
}

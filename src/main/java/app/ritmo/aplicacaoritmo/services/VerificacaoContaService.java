package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.TokenVerificacao;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.RedefinirSenhaDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.EmailHash;
import app.ritmo.aplicacaoritmo.infra.security.TokenDigest;
import app.ritmo.aplicacaoritmo.repositories.TokenVerificacaoRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class VerificacaoContaService {
    private static final String VALIDAR_EMAIL = "VALIDAR_EMAIL";
    private static final String RECUPERAR_SENHA = "RECUPERAR_SENHA";

    private final UsuarioRepository usuarioRepository;
    private final TokenVerificacaoRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AuditoriaService auditoriaService;
    private final Clock clock;

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    @Transactional
    public void confirmarEmail(String valorToken) {
        TokenVerificacao token = consumirToken(valorToken, VALIDAR_EMAIL);
        Usuario usuario = usuarioRepository.findById(token.getUsuarioId())
                .orElseThrow(() -> new NegocioException("Este link de confirmação é inválido."));
        usuario.marcarEmailVerificado(LocalDateTime.now(clock));
        token.consumir(LocalDateTime.now(clock));
        auditoriaService.registrar(
                usuario.getEmail(),
                AcaoAuditoria.VALIDAR_EMAIL,
                "Confirmou o endereço de e-mail."
        );
    }

    @Transactional
    public void solicitarRecuperacao(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        Usuario usuario = usuarioRepository.findByEmailHash(EmailHash.of(email)).orElse(null);
        if (usuario == null || usuario.getStatus() != app.ritmo.aplicacaoritmo.domain.StatusCadastro.ATIVO) {
            return;
        }

        String valorToken = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(UUID.randomUUID().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8))
                + UUID.randomUUID().toString().replace("-", "");
        tokenRepository.save(new TokenVerificacao(
                UUID.randomUUID(),
                TokenDigest.of(valorToken),
                RECUPERAR_SENHA,
                usuario.getId(),
                LocalDateTime.now(clock).plus(Duration.ofHours(1))
        ));
        try {
            emailService.enviar(
                    usuario.getEmail(),
                    "Redefinição de senha do Ritmo",
                    "Para escolher uma nova senha, acesse:\n\n"
                            + publicBaseUrl + "/redefinir-senha?token=" + valorToken
                            + "\n\nO link expira em uma hora e só pode ser usado uma vez."
            );
        } catch (IllegalStateException | org.springframework.mail.MailException ex) {
            log.error("Não foi possível enviar o e-mail de recuperação para o usuário {}.", usuario.getId(), ex);
        }
        auditoriaService.registrar(
                usuario.getEmail(),
                AcaoAuditoria.SOLICITAR_RECUPERACAO_SENHA,
                "Solicitou instruções para redefinir a senha."
        );
    }

    @Transactional
    public void redefinirSenha(RedefinirSenhaDTO dto) {
        if (!dto.senha().equals(dto.confirmarSenha())) {
            throw new NegocioException("A confirmação da senha não corresponde.");
        }
        TokenVerificacao token = consumirToken(dto.token(), RECUPERAR_SENHA);
        Usuario usuario = usuarioRepository.findById(token.getUsuarioId())
                .orElseThrow(() -> new NegocioException("Este link de redefinição é inválido."));
        if (dto.senha().equalsIgnoreCase(usuario.getEmail())) {
            throw new NegocioException("A senha não pode ser igual ao e-mail.");
        }
        usuario.redefinirSenha(passwordEncoder.encode(dto.senha()));
        token.consumir(LocalDateTime.now(clock));
        auditoriaService.registrar(
                usuario.getEmail(),
                AcaoAuditoria.REDEFINIR_SENHA,
                "Redefiniu a senha por link de recuperação enviado por e-mail."
        );
    }

    private TokenVerificacao consumirToken(String valor, String finalidade) {
        if (valor == null || valor.isBlank()) {
            throw new NegocioException("Este link é inválido ou expirou.");
        }
        return tokenRepository.buscarValidoParaConsumo(
                        TokenDigest.of(valor),
                        finalidade,
                        LocalDateTime.now(clock)
                )
                .orElseThrow(() -> new NegocioException("Este link é inválido, expirou ou já foi utilizado."));
    }
}

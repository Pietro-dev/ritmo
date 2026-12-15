package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.domain.TokenVerificacao;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.UsuarioInputDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.EmailHash;
import app.ritmo.aplicacaoritmo.repositories.TokenVerificacaoRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CadastroService {
    public static final String VERSAO_TERMO_MENORES = "menores-v1";
    private static final Duration VALIDADE_CONFIRMACAO = Duration.ofHours(24);
    private static final Duration INTERVALO_REENVIO = Duration.ofMinutes(1);

    private final UsuarioRepository usuarioRepository;
    private final TokenVerificacaoRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final CadastroParentalTokenService parentalTokenService;
    private final AuditoriaService auditoriaService;
    private final Clock clock;

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    @Transactional
    public CadastroParentalTokenService.TokenEmitido iniciarCadastroParental(UsuarioInputDTO dto) {
        // valida dto de cadastro
        validarCadastro(dto);
        if (dto.emailResponsavel() == null || dto.emailResponsavel().isBlank()) {
            throw new NegocioException("Informe o e-mail do responsável legal.");
        }
        if (dto.email().trim().equalsIgnoreCase(dto.emailResponsavel().trim())) {
            throw new NegocioException("O e-mail do responsável deve ser diferente do e-mail do estudante.");
        }
        String senhaHash = passwordEncoder.encode(dto.senha());
        // cria o token
        var token = parentalTokenService.emitir(dto, senhaHash);
        String link = publicBaseUrl + "/autorizar-cadastro?token=" + token.valor();
        emailService.enviar(
                dto.emailResponsavel().trim().toLowerCase(),
                "Autorização de cadastro no Ritmo",
                "Um cadastro infantil foi iniciado no Ritmo. Para analisar os dados tratados e autorizar "
                        + "expressamente a criação da conta, acesse:\n\n" + link
                        + "\n\nEste link expira em 30 minutos e só pode ser usado uma vez."
        );
        return token;
    }

    @Transactional
    public void iniciarCadastroAdulto(UsuarioInputDTO dto) {
        validarCadastro(dto);
        if (!dto.aceitouTermo()) {
            throw new NegocioException("Você deve aceitar os Termos de Uso e a Política de Privacidade.");
        }
        Usuario usuario = new Usuario(
                dto.nome().trim(),
                dto.email().trim().toLowerCase(),
                passwordEncoder.encode(dto.senha()),
                Role.ROLE_ESTUDANTE,
                StatusCadastro.PENDENTE_VERIFICACAO_EMAIL,
                LocalDateTime.now(clock)
        );
        usuario = usuarioRepository.save(usuario);
        auditoriaService.registrar(
                usuario.getEmail(),
                AcaoAuditoria.CRIAR_CONTA,
                "Criou uma conta de estudante aguardando confirmação de e-mail."
        );

        enviarConfirmacaoEmail(usuario);
    }

    @Transactional
    public void concluirAutorizacaoParental(
            CadastroParentalTokenService.DadosCadastro dados,
            HttpServletRequest request
    ) {
        if (clock.instant().getEpochSecond() >= dados.expiraEmEpoch()) {
            throw new NegocioException("O link de autorização expirou.");
        }
        if (tokenRepository.existsByJti(dados.jti())) {
            throw new NegocioException("Este link de autorização já foi utilizado.");
        }
        if (usuarioRepository.findByEmailHash(EmailHash.of(dados.email())).isPresent()) {
            throw new NegocioException("Não foi possível concluir o cadastro. Solicite um novo link.");
        }

        LocalDateTime agoraUtc = LocalDateTime.now(Clock.systemUTC());
        Usuario usuario = new Usuario(
                dados.nome(),
                dados.email(),
                dados.senhaHash(),
                Role.ROLE_ESTUDANTE,
                StatusCadastro.PENDENTE_VERIFICACAO_EMAIL,
                agoraUtc
        );
        usuarioRepository.save(usuario);
        tokenRepository.save(new TokenVerificacao(
                dados.jti(), null, "CONSENTIMENTO_PARENTAL", usuario.getId(),
                LocalDateTime.ofInstant(
                        java.time.Instant.ofEpochSecond(dados.expiraEmEpoch()),
                        clock.getZone()
                )
        ));
        auditoriaService.registrar(
                usuario.getEmail(),
                AcaoAuditoria.CRIAR_CONTA,
                "Criou uma conta de estudante com autorização do responsável legal (termo "
                        + VERSAO_TERMO_MENORES + "), aguardando confirmação de e-mail."
        );
        enviarConfirmacaoEmail(usuario);
    }

    private void enviarConfirmacaoEmail(Usuario usuario) {
        String tokenValor = UUID.randomUUID().toString() + "." + UUID.randomUUID();
        String tokenHash = app.ritmo.aplicacaoritmo.infra.security.TokenDigest.of(tokenValor);
        LocalDateTime expiraEm = LocalDateTime.now(clock).plus(VALIDADE_CONFIRMACAO);
        tokenRepository.save(new TokenVerificacao(
                UUID.randomUUID(), tokenHash, "VALIDAR_EMAIL", usuario.getId(), expiraEm
        ));
        emailService.enviar(
                usuario.getEmail(),
                "Confirme seu e-mail no Ritmo",
                "Para ativar sua conta, acesse:\n\n"
                        + publicBaseUrl + "/confirmar-email?token=" + tokenValor
                        + "\n\nO link expira em 24 horas."
        );
    }

    @Transactional
    public void reenviarConfirmacaoEmail(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        Usuario usuario = usuarioRepository.buscarPorEmailHashComBloqueio(EmailHash.of(email)).orElse(null);
        if (usuario == null || usuario.getStatus() != StatusCadastro.PENDENTE_VERIFICACAO_EMAIL) {
            return;
        }
        LocalDateTime limite = LocalDateTime.now(clock).plus(VALIDADE_CONFIRMACAO).minus(INTERVALO_REENVIO);
        if (tokenRepository.existsByUsuarioIdAndFinalidadeAndExpiresAtAfter(
                usuario.getId(), "VALIDAR_EMAIL", limite)) {
            return;
        }
        enviarConfirmacaoEmail(usuario);
    }

    public CadastroParentalTokenService.DadosCadastro validarTokenParental(String token) {
        var dados = parentalTokenService.validar(token);
        if (tokenRepository.existsByJti(dados.jti())) {
            throw new NegocioException("Este link de autorização já foi utilizado.");
        }

        return dados;
    }

    public boolean autorizacaoParentalConcluida(UUID jti) {
        return tokenRepository.existsByJtiAndFinalidade(jti, "CONSENTIMENTO_PARENTAL");
    }

    private void validarCadastro(UsuarioInputDTO dto) {
        if (dto == null || dto.nome() == null || dto.nome().isBlank()
                || dto.email() == null || dto.email().isBlank()
                || dto.senha() == null || dto.senha().isBlank()) {
            throw new NegocioException("Preencha todos os dados obrigatórios do cadastro.");
        }
        if (dto.senha().equalsIgnoreCase(dto.email().trim())) {
            throw new NegocioException("A senha não pode ser igual ao e-mail.");
        }
        if (usuarioRepository.findByEmailHash(EmailHash.of(dto.email())).isPresent()) {
            throw new NegocioException("Já existe uma conta associada a este e-mail.");
        }
    }
}

package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.dto.UsuarioInputDTO;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CadastroParentalTokenService {
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    public static final Duration VALIDADE = Duration.ofMinutes(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Value("${app.email.encryption-key:}")
    private String chaveConfigurada;

    public TokenEmitido emitir(UsuarioInputDTO cadastro, String senhaHash) {
        UUID jti = UUID.randomUUID();
        Instant expiraEm = Instant.now(clock).plus(VALIDADE);
        DadosCadastro dados = new DadosCadastro(
                cadastro.nome().trim(),
                cadastro.email().trim().toLowerCase(),
                senhaHash,
                cadastro.emailResponsavel().trim().toLowerCase(),
                jti,
                expiraEm.getEpochSecond()
        );
        return new TokenEmitido(cifrar(dados), jti, expiraEm);
    }

    public DadosCadastro validar(String token) {
        try {
            byte[] pacote = Base64.getUrlDecoder().decode(token);
            ByteBuffer buffer = ByteBuffer.wrap(pacote);
            byte[] iv = new byte[IV_BYTES];
            buffer.get(iv);
            byte[] criptografado = new byte[buffer.remaining()];
            buffer.get(criptografado);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, chave(), new GCMParameterSpec(TAG_BITS, iv));
            DadosCadastro dados = objectMapper.readValue(cipher.doFinal(criptografado), DadosCadastro.class);
            if (Instant.now(clock).getEpochSecond() >= dados.expiraEmEpoch()) {
                throw new IllegalArgumentException("O link de autorização expirou.");
            }
            return dados;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("O link de autorização é inválido.", ex);
        }
    }

    private String cifrar(DadosCadastro dados) {
        try {
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, chave(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] resultado = cipher.doFinal(objectMapper.writeValueAsBytes(dados));
            ByteBuffer pacote = ByteBuffer.allocate(iv.length + resultado.length);
            pacote.put(iv).put(resultado);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(pacote.array());
        } catch (Exception ex) {
            throw new IllegalStateException("Não foi possível proteger os dados do cadastro parental.", ex);
        }
    }

    private SecretKeySpec chave() throws Exception {
        if (chaveConfigurada == null || chaveConfigurada.isBlank()) {
            throw new IllegalStateException("Configure EMAIL_ENCRYPTION_KEY.");
        }
        return new SecretKeySpec(
                MessageDigest.getInstance("SHA-256")
                        .digest(chaveConfigurada.getBytes(StandardCharsets.UTF_8)),
                "AES"
        );
    }

    public record TokenEmitido(String valor, UUID jti, Instant expiraEm) {
    }

    public record DadosCadastro(
            String nome,
            String email,
            String senhaHash,
            String emailResponsavel,
            UUID jti,
            long expiraEmEpoch
    ) {
    }
}

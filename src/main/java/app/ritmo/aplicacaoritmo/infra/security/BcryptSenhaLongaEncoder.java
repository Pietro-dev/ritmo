package app.ritmo.aplicacaoritmo.infra.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

// BCrypt só aceita 72 bytes: senhas maiores passam antes por SHA-256 para não serem truncadas.
// Senhas de até 72 bytes continuam compatíveis com os hashes já gravados.
public class BcryptSenhaLongaEncoder implements PasswordEncoder {
    private static final int LIMITE_BYTES = 72;
    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence senha) {
        return delegate.encode(preparar(senha));
    }

    @Override
    public boolean matches(CharSequence senha, String hash) {
        return delegate.matches(preparar(senha), hash);
    }

    @Override
    public boolean upgradeEncoding(String hash) {
        return delegate.upgradeEncoding(hash);
    }

    private static String preparar(CharSequence senha) {
        String texto = senha.toString();
        if (texto.getBytes(StandardCharsets.UTF_8).length <= LIMITE_BYTES) {
            return texto;
        }
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(resumo);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

package app.ritmo.aplicacaoritmo.infra.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BcryptSenhaLongaEncoderTest {
    private final BcryptSenhaLongaEncoder encoder = new BcryptSenhaLongaEncoder();

    @Test
    void aceitaSenhaLongaSemTruncar() {
        String longa = "Aa1!" + "x".repeat(100);
        String hash = encoder.encode(longa);

        assertTrue(encoder.matches(longa, hash));
        assertEquals(false, encoder.matches(longa + "y", hash));
    }

    @Test
    void mantemCompatibilidadeComBcryptPuro() {
        String hash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("Senha123!");

        assertTrue(encoder.matches("Senha123!", hash));
    }
}

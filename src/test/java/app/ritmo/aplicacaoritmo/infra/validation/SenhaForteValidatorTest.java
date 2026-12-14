package app.ritmo.aplicacaoritmo.infra.validation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SenhaForteValidatorTest {
    private final SenhaForteValidator validator = new SenhaForteValidator();

    @Test
    void validaOsRequisitosDeComplexidade() {
        assertTrue(validator.isValid("Senha123!", null));
        assertFalse(validator.isValid("senha123!", null));
        assertFalse(validator.isValid("SENHA123!", null));
        assertFalse(validator.isValid("Senhaabc!", null));
        assertFalse(validator.isValid("Senha1234", null));
        assertFalse(validator.isValid("12345678", null));
    }

    @Test
    void aceitaSenhasLongasEExigeMinimoDeOitoCaracteres() {
        assertTrue(validator.isValid("Aa1!" + "x".repeat(69), null));
        assertTrue(validator.isValid("Aa1!áááááááááááááááááááááááááááááááááááá", null));
        assertFalse(validator.isValid("Aa1!xyz", null));
        assertTrue(validator.isValid(null, null));
    }
}

package app.ritmo.aplicacaoritmo.infra.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Locale;
import java.util.Set;

public class SenhaForteValidator implements ConstraintValidator<SenhaForte, String> {
    private static final Set<String> SENHAS_OBVIAS = Set.of(
            "password", "password1", "12345678", "qwerty123", "senha123", "admin123"
    );

    @Override
    public boolean isValid(String senha, ConstraintValidatorContext context) {
        if (senha == null || senha.isBlank()) {
            return true;
        }
        int tamanho = senha.codePointCount(0, senha.length());
        return tamanho >= 8
                && senha.matches("(?s).*\\p{Lu}.*")
                && senha.matches("(?s).*\\p{Ll}.*")
                && senha.matches("(?s).*\\d.*")
                && senha.matches("(?s).*[^\\p{L}\\p{N}\\s].*")
                && !SENHAS_OBVIAS.contains(senha.toLowerCase(Locale.ROOT));
    }
}

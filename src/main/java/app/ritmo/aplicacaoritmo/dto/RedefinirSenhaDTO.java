package app.ritmo.aplicacaoritmo.dto;

import app.ritmo.aplicacaoritmo.infra.validation.SenhaForte;
import jakarta.validation.constraints.NotBlank;

public record RedefinirSenhaDTO(
        @NotBlank(message = "O link de redefinição é inválido.")
        String token,
        @NotBlank(message = "Informe a nova senha.")
        @SenhaForte
        String senha,
        @NotBlank(message = "Confirme a nova senha.")
        String confirmarSenha
) {
}

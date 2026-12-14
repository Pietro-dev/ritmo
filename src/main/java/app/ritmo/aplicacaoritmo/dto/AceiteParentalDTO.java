package app.ritmo.aplicacaoritmo.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

public record AceiteParentalDTO(
        @NotBlank(message = "O link de autorização está inválido.")
        String token,
        @AssertTrue(message = "É necessário autorizar expressamente o tratamento dos dados.")
        boolean consentimentoExpresso
) {
}

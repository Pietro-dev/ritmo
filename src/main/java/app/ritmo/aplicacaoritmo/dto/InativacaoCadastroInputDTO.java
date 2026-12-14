package app.ritmo.aplicacaoritmo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

public record InativacaoCadastroInputDTO(
        @NotBlank(message = "Informe o motivo da inativação.")
        @Size(max = 500, message = "O motivo pode ter até 500 caracteres.")
        String motivo,

        @NotNull(message = "Informe até quando o cadastro ficará inativo.")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        LocalDateTime inativadoAte
) {
}

package app.ritmo.aplicacaoritmo.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record TriagemEtariaDTO(
        @NotNull(message = "Informe sua data de nascimento.")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate dataNascimento
) {
}

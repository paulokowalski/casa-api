package com.kowalski.casaapi.fatura;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

@Schema(description = "Situação da fatura")
public record FaturaInput(
        @NotNull(message = "Informe se a fatura está paga")
        @Schema(description = "Fatura paga", example = "true", requiredMode = Schema.RequiredMode.REQUIRED) Boolean paga,
        @Schema(description = "Data do pagamento (aaaa-mm-dd)", example = "2026-11-10") LocalDate dataPagamento) {
}

package com.kowalski.casaapi.passagens;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record RotaAtivaInput(
        @Schema(description = "false = pausa (o robô não busca, o histórico fica); true = retoma", example = "false")
        @NotNull(message = "Informe se a rota fica ativa") Boolean ativa) {
}

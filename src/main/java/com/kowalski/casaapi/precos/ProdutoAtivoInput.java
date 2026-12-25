package com.kowalski.casaapi.precos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ProdutoAtivoInput(
        @Schema(description = "false = pausa (o robô não busca, o histórico fica); true = retoma", example = "false")
        @NotNull(message = "Informe se o produto fica ativo") Boolean ativo) {
}

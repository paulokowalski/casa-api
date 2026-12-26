package com.kowalski.casaapi.precos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record NovaCompraDeProdutoInput(
        @Schema(description = "Produto comprado", example = "7") @NotNull(message = "Informe o produto") Long produtoId,
        @Schema(description = "true = o robô continua buscando por 7 dias, contados da compra; false (padrão) = pausa o produto")
        Boolean vigiar,
        @NotNull(message = "Informe a compra") @Valid CompraDeProdutoInput compra) {

    public NovaCompraDeProdutoInput {
        vigiar = vigiar != null && vigiar;
    }
}

package com.kowalski.casaapi.passagens;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record NovaCompraInput(
        @Schema(description = "Rota em que a compra foi feita; ela é pausada", example = "7")
        @NotNull(message = "Informe a rota") Long rotaId,
        @Schema(description = "true = cria o compromisso da viagem na Agenda de quem está registrando (padrão false)") Boolean naAgenda,
        @NotNull(message = "Informe a compra") @Valid CompraInput compra) {

    public NovaCompraInput {
        naAgenda = naAgenda != null && naAgenda;
    }
}

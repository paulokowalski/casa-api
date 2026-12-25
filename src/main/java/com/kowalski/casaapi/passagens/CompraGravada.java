package com.kowalski.casaapi.passagens;

import io.swagger.v3.oas.annotations.media.Schema;

public record CompraGravada(
        CompraDePassagem compra,
        @Schema(description = "A compra foi gravada, mas a Agenda não: o compromisso não foi criado ou não mudou")
        boolean falhouNaAgenda) {
}

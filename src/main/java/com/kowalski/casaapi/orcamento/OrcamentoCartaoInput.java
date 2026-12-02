package com.kowalski.casaapi.orcamento;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Orçamento do cartão no mês")
public record OrcamentoCartaoInput(
        @Schema(description = "Teto de gastos no cartão; vazio ou zero volta a usar o orçamento do cadastro a partir do mês", example = "3000.00") BigDecimal valor) {

    public boolean semValorProprio() {
        return valor == null || valor.signum() <= 0;
    }
}

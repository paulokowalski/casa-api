package com.kowalski.casaapi.compra;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Uma parcela que cai na fatura do cartão")
public record ParcelaDaFatura(
        @Schema(description = "Id da compra") UUID compraId,
        @Schema(example = "TV 55 POLEGADAS") String produto,
        @Schema(example = "PAULO") String pessoa,
        @Schema(example = "2026-11-15") LocalDate dataCompra,
        @Schema(description = "Vencimento da parcela", example = "2026-12-15") LocalDate dataParcela,
        @Schema(example = "1") Integer numeroParcela,
        @Schema(example = "10") Integer numeroParcelas,
        @Schema(example = "240.00") BigDecimal valor) {
}

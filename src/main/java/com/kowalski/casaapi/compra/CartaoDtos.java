package com.kowalski.casaapi.compra;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public final class CartaoDtos {

    private CartaoDtos() {
    }

    @Schema(description = "Cartão de crédito usado nas compras")
    public record CartaoInput(@Schema(example = "NUBANK") String nome,
                              @Schema(description = "Dia em que vence a fatura (1 a 31); vazio = fatura fora da agenda", example = "10")
                              Integer diaVencimento) {
    }

    @Schema(description = "Cartão de crédito")
    public record CartaoResponse(UUID id, String nome, Integer diaVencimento,
                                 @Schema(description = "Quantas compras usam o cartão") long compras) {
    }
}

package com.kowalski.casaapi.precos;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CompraDeProduto(
        long id,
        @Schema(description = "Vazio = o produto foi excluído") Long produtoId,
        @Schema(description = "Nome do produto no dia do registro; continua aqui se ele for excluído") String produto,
        @Schema(description = "Vazia = não informada") String loja,
        BigDecimal valorPago,
        @Schema(description = "Média dos 30 dias até o dia da compra (vazia = poucas buscas)") BigDecimal mediaDaEpoca,
        LocalDate compradoEm,
        @Schema(description = "Último dia da vigia (vazio = sem vigia)") LocalDate vigiarAte) {
}

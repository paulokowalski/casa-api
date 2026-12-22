package com.kowalski.casaapi.filtro;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cartão para escolher na compra, com os dias que definem a fatura")
public record TipoDeLancamentoResponse(
        @Schema(description = "Id do cartão, enviado em tipoLancamentoId") String codigo,
        @Schema(description = "Nome do cartão", example = "NUBANK") String descricao,
        @Schema(description = "Dia em que a fatura fecha; vazio se não informado", example = "25") Integer diaFechamento,
        @Schema(description = "Dia em que a fatura vence; vazio se não informado", example = "5") Integer diaVencimento) {
}

package com.kowalski.casaapi.despesa;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Despesas", description = "Totais de gastos no cartão por mês")
interface DespesaControllerDoc {

    @Operation(summary = "Totais do cartão no ano",
            description = "Para cada mês (01 a 12): total das parcelas, quanto é de compras parceladas e quanto é de compras à vista.")
    @ApiResponse(responseCode = "200", description = "Totais por mês")
    @ApiResponse(responseCode = "404", description = "Nenhuma despesa no ano")
    DespesaAnualResponse doAno(@Parameter(description = "Ano", example = "2026") String ano,
                               @Parameter(description = "Nome da pessoa", example = "PAULO") String pessoa);
}

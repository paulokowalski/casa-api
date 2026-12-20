package com.kowalski.casaapi.renda;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Renda", description = "Renda mensal da pessoa")
interface RendaControllerDoc {

    @Operation(summary = "Renda do mês",
            description = "Sem valor cadastrado no mês, vale o do último mês anterior que tiver (`herdada = true`, "
                    + "`origem` = mês de onde veio). Sem nenhum, `valor` vem nulo.")
    RendaResponse obter(@Parameter(description = "Ano", example = "2026") int ano,
                        @Parameter(description = "Mês (1 a 12)", example = "11") int mes,
                        @Parameter(description = "Id da pessoa", example = "1") Long pessoaId);

    @Operation(summary = "Definir renda a partir do mês",
            description = "O valor vale para este mês e os seguintes, até outro mês ter valor próprio. "
                    + "Sem valor próprio, vale a renda do cadastro da pessoa. Valor vazio ou zero volta a usar a renda do cadastro "
                    + "a partir do mês (ou fica sem renda, se o cadastro não tiver).")
    @ApiResponse(responseCode = "200", description = "Renda salva")
    @ApiResponse(responseCode = "404", description = "Pessoa não encontrada")
    RendaResponse salvar(@Parameter(description = "Ano", example = "2026") int ano,
                         @Parameter(description = "Mês (1 a 12)", example = "11") int mes,
                         @Parameter(description = "Id da pessoa", example = "1") Long pessoaId,
                         RendaInput input);
}

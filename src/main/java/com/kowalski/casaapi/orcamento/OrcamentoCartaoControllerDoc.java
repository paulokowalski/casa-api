package com.kowalski.casaapi.orcamento;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Orçamento do cartão", description = "Teto de gastos mensal no cartão, usado na Gestão de Cartão")
interface OrcamentoCartaoControllerDoc {

    @Operation(summary = "Orçamento do cartão no mês",
            description = "Sem valor próprio no mês, vale o do último mês anterior que tiver (`herdado = true`); sem nenhum, "
                    + "vale o orçamento do cadastro da pessoa (`doCadastro = true`). Sem nada, `valor` vem nulo.")
    OrcamentoCartaoResponse obter(@Parameter(description = "Ano", example = "2026") int ano,
                                  @Parameter(description = "Mês (1 a 12)", example = "11") int mes,
                                  @Parameter(description = "Id da pessoa", example = "1") Long pessoaId);

    @Operation(summary = "Definir orçamento do cartão a partir do mês",
            description = "O valor vale para este mês e os seguintes, até outro mês ter valor próprio. Valor vazio ou zero "
                    + "volta a usar o orçamento do cadastro a partir do mês (ou fica sem orçamento, se o cadastro não tiver).")
    @ApiResponse(responseCode = "200", description = "Orçamento salvo")
    @ApiResponse(responseCode = "404", description = "Pessoa não encontrada")
    OrcamentoCartaoResponse salvar(@Parameter(description = "Ano", example = "2026") int ano,
                                   @Parameter(description = "Mês (1 a 12)", example = "11") int mes,
                                   @Parameter(description = "Id da pessoa", example = "1") Long pessoaId,
                                   OrcamentoCartaoInput input);
}

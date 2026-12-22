package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.MensagemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

@Tag(name = "Compras", description = "Compras no cartão e suas parcelas mensais")
interface CompraControllerDoc {

    @Operation(summary = "Listar compras",
            description = "Compras sem as parcelas. Sem `pessoa`, o admin recebe as de todos e o usuário só as próprias.")
    List<CompraRegistroResponse> listar(@Parameter(description = "Nome da pessoa (sem diferença de maiúsculas)", example = "PAULO") String pessoa,
                                        @Parameter(description = "Nome do cartão; `TODOS` ou vazio não filtra", example = "NUBANK") String cartao);

    @Operation(summary = "Parcelas de um período",
            description = "Todas as parcelas com vencimento entre `de` e `ate` (inclusive), numa chamada só. "
                    + "O período pode ter no máximo 36 meses. Ordenadas da compra cadastrada mais recente para a mais antiga.")
    CompraResponse parcelasDoPeriodo(@Parameter(description = "Primeiro mês (aaaa-mm)", example = "2026-08") String de,
                                     @Parameter(description = "Último mês (aaaa-mm), inclusive", example = "2027-11") String ate,
                                     @Parameter(description = "Nome da pessoa", example = "PAULO") String pessoa,
                                     @Parameter(description = "Nome do cartão ou `TODOS`", example = "TODOS") String cartao);

    @Operation(summary = "Parcelas de um mês",
            description = "Parcelas que vencem no mês, com filtro opcional de cartão e de última parcela.")
    CompraResponse parcelasDoMes(@Parameter(description = "Ano", example = "2026") String ano,
                                 @Parameter(description = "Mês (1 a 12, com ou sem zero à esquerda)", example = "11") String mes,
                                 @Parameter(description = "Nome da pessoa", example = "PAULO") String pessoa,
                                 @Parameter(description = "Nome do cartão ou `TODOS`", example = "TODOS") String cartao,
                                 @Parameter(description = "`SIM` = só últimas parcelas, `NAO` = sem as últimas, `TODOS` = todas", example = "TODOS") String ultimaParcela);

    @Operation(summary = "Cadastrar compra",
            description = "Gera as parcelas a partir da fatura informada em `primeiraFatura` ou, sem ela, da calculada pelo fechamento e vencimento do cartão (sem os dois dias, o mês seguinte à compra). Com várias pessoas em "
                    + "`nomePessoaCompra` (separadas por vírgula), o valor é dividido igualmente e cada uma ganha a sua compra. "
                    + "Valor negativo registra estorno/crédito.")
    @ApiResponse(responseCode = "201", description = "Compra cadastrada")
    @ApiResponse(responseCode = "404", description = "Tipo de lançamento (cartão) ou categoria não encontrados")
    MensagemResponse criar(@Valid CompraInput input);

    @Operation(summary = "Editar compra", description = "Substitui os dados e recria todas as parcelas. Sem `primeiraFatura`, a fatura só é recalculada se a data ou o cartão mudou.")
    @ApiResponse(responseCode = "200", description = "Compra editada")
    @ApiResponse(responseCode = "404", description = "Compra não encontrada (ou de outra pessoa)")
    MensagemResponse editar(@Parameter(description = "Id da compra") UUID id, @Valid CompraInput input);

    @Operation(summary = "Excluir compra", description = "Remove a compra e todas as suas parcelas.")
    @ApiResponse(responseCode = "204", description = "Compra excluída")
    @ApiResponse(responseCode = "404", description = "Compra não encontrada (ou de outra pessoa)")
    void excluir(@Parameter(description = "Id da compra") UUID id);
}

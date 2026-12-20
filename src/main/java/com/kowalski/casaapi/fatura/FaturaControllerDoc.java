package com.kowalski.casaapi.fatura;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Faturas", description = "Situação de pagamento da fatura do cartão em cada mês")
interface FaturaControllerDoc {

    @Operation(summary = "Situação da fatura no mês", description = "Se não houver registro, vem como não paga.")
    FaturaResponse obter(@Parameter(description = "Ano", example = "2026") int ano,
                         @Parameter(description = "Mês (1 a 12)", example = "11") int mes,
                         @Parameter(description = "Id da pessoa", example = "1") Long pessoaId);

    @Operation(summary = "Marcar fatura como paga ou não paga")
    FaturaResponse salvar(@Parameter(description = "Ano", example = "2026") int ano,
                          @Parameter(description = "Mês (1 a 12)", example = "11") int mes,
                          @Parameter(description = "Id da pessoa", example = "1") Long pessoaId,
                          @Valid FaturaInput input);
}

package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

@Tag(name = "Faturas", description = "Faturas dos cartões em que a pessoa tem parcelas")
interface FaturaControllerDoc {

    @Operation(summary = "Faturas da pessoa no período",
            description = "Uma por cartão e mês em que a pessoa tem parcela, com o total só dela. Até 36 meses por consulta.")
    List<FaturaResponse> listar(@Parameter(description = "Id da pessoa", example = "1") Long pessoaId,
                                @Parameter(description = "Primeiro mês (aaaa-mm)", example = "2026-01") String de,
                                @Parameter(description = "Último mês (aaaa-mm)", example = "2026-12") String ate);

    @Operation(summary = "Marcar a fatura de um cartão como paga ou não paga",
            description = "Vale para o cartão inteiro, como na tela de Cartões. Quem não é administrador só marca cartão "
                    + "em que tem parcela no mês. Sem data do pagamento, vale a data de hoje.")
    SituacaoDaFatura marcar(@Parameter(description = "Ano", example = "2026") int ano,
                            @Parameter(description = "Mês (1 a 12)", example = "11") int mes,
                            @Parameter(description = "Id do cartão") UUID cartaoId,
                            @Valid SituacaoDaFaturaInput dados);
}

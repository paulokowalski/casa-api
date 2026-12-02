package com.kowalski.casaapi.orcamento;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.kowalski.casaapi.comum.Competencias.formatar;

@Schema(description = "Orçamento do cartão no mês")
public record OrcamentoCartaoResponse(
        @Schema(description = "Mês no formato aaaa-mm", example = "2026-11") String competencia,
        @Schema(description = "Teto de gastos no cartão; nulo se não houver", example = "3000.00") BigDecimal valor,
        @Schema(description = "Mês (aaaa-mm) de onde o valor veio", example = "2026-03") String origem,
        @Schema(description = "true se o valor veio de um mês anterior", example = "true") boolean herdado,
        @Schema(description = "true se o valor é o orçamento do cadastro da pessoa (o mês não tem valor próprio)", example = "false") boolean doCadastro) {

    public static OrcamentoCartaoResponse de(LocalDate competencia, OrcamentoCartaoMensal orcamento) {
        LocalDate origem = orcamento.getId().competencia();
        return new OrcamentoCartaoResponse(formatar(competencia), orcamento.getValor(), formatar(origem),
                !origem.equals(competencia), false);
    }

    public static OrcamentoCartaoResponse doCadastro(LocalDate competencia, BigDecimal valor) {
        return new OrcamentoCartaoResponse(formatar(competencia), valor, null, false, true);
    }

    public static OrcamentoCartaoResponse semValor(LocalDate competencia) {
        return new OrcamentoCartaoResponse(formatar(competencia), null, null, false, false);
    }
}

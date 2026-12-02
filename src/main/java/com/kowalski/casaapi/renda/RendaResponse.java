package com.kowalski.casaapi.renda;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

import static com.kowalski.casaapi.comum.Competencias.formatar;

@Schema(description = "Renda do mês")
public record RendaResponse(
        @Schema(description = "Mês no formato aaaa-mm", example = "2026-11") String competencia,
        @Schema(description = "Valor da renda; nulo se nunca foi informada ou se foi removida", example = "8500.00") BigDecimal valor,
        @Schema(description = "Mês (aaaa-mm) de onde o valor veio", example = "2026-03") String origem,
        @Schema(description = "true se o valor veio de um mês anterior", example = "true") boolean herdada,
        @Schema(description = "true se o valor é a renda do cadastro da pessoa (o mês não tem valor próprio)", example = "false") boolean doCadastro) {

    public static RendaResponse de(LocalDate competencia, RendaMensal renda) {
        LocalDate origem = renda.getId().competencia();
        return new RendaResponse(formatar(competencia), renda.getValor(), formatar(origem), !origem.equals(competencia), false);
    }

    public static RendaResponse doCadastro(LocalDate competencia, BigDecimal valor) {
        return new RendaResponse(formatar(competencia), valor, null, false, true);
    }

    public static RendaResponse semValor(LocalDate competencia) {
        return new RendaResponse(formatar(competencia), null, null, false, false);
    }
}

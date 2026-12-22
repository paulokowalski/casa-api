package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.compra.TotalDoCartaoNoMes;
import com.kowalski.casaapi.comum.Competencias;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Fatura de um cartão num mês, com o total das parcelas da pessoa")
public record FaturaResponse(
        @Schema(description = "Id do cartão") UUID cartaoId,
        @Schema(description = "Nome do cartão", example = "NUBANK") String cartao,
        @Schema(description = "Mês no formato aaaa-mm", example = "2026-11") String competencia,
        @Schema(description = "Dia em que a fatura vence; vazio se o cartão não tiver vencimento", example = "2026-11-10") LocalDate vencimento,
        @Schema(description = "Soma das parcelas da pessoa nessa fatura", example = "1500.00") BigDecimal total,
        @Schema(description = "Fatura paga", example = "true") boolean paga,
        @Schema(description = "Data do pagamento", example = "2026-11-10") LocalDate dataPagamento) {

    static FaturaResponse de(TotalDoCartaoNoMes total, LocalDate dataPagamento) {
        LocalDate competencia = total.competencia().atDay(1);
        LocalDate vencimento = total.diaVencimento() == null ? null
                : Competencias.vencimento(competencia, total.diaVencimento());
        return new FaturaResponse(total.cartaoId(), total.cartao(), Competencias.formatar(competencia), vencimento,
                total.total(), dataPagamento != null, dataPagamento);
    }
}

package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.Competencias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class CartaoDtos {

    static final int TAMANHO_MAXIMO_NOME = 60;
    private static final String FECHAMENTO_INVALIDO = "O dia de fechamento vai de 1 a 31";
    private static final String DIA_INVALIDO = "O dia de vencimento vai de 1 a 31";

    private CartaoDtos() {
    }

    @Schema(description = "Cartão de crédito usado nas compras")
    public record CartaoInput(@Schema(example = "NUBANK")
                              @NotBlank(message = "Informe o nome do cartão")
                              @Size(max = TAMANHO_MAXIMO_NOME, message = "O nome pode ter até {max} caracteres")
                              String nome,
                              @Schema(description = "Dia em que a fatura fecha (1 a 31); com o vencimento, define a fatura das compras novas. "
                                      + "Vazio = a 1ª parcela cai no mês seguinte ao da compra", example = "25")
                              @Min(value = 1, message = FECHAMENTO_INVALIDO)
                              @Max(value = 31, message = FECHAMENTO_INVALIDO)
                              Integer diaFechamento,
                              @Schema(description = "Dia em que vence a fatura (1 a 31); vazio = fatura fora da agenda", example = "10")
                              @Min(value = 1, message = DIA_INVALIDO)
                              @Max(value = 31, message = DIA_INVALIDO)
                              Integer diaVencimento) {

        public CartaoInput {
            if (nome != null) nome = nome.strip();
        }
    }

    @Schema(description = "Cartão de crédito")
    public record CartaoResponse(UUID id, String nome, Integer diaFechamento, Integer diaVencimento,
                                 @Schema(description = "Quantas compras usam o cartão") long compras) {
    }

    @Schema(description = "Fatura do cartão num mês: as parcelas que vencem nele, de todas as pessoas")
    public record FaturaDoCartao(@Schema(example = "2026") int ano,
                                 @Schema(description = "1 a 12", example = "12") int mes,
                                 @Schema(example = "1530.40") BigDecimal total,
                                 @Schema(description = "Fatura marcada como paga", example = "true") boolean paga,
                                 @Schema(description = "Data do pagamento; vazio se não estiver paga", example = "2026-12-10")
                                 LocalDate dataPagamento,
                                 List<ParcelaDaFatura> parcelas) {

        public static List<FaturaDoCartao> agrupar(List<ParcelaDaFatura> parcelas, Map<YearMonth, LocalDate> pagamentos) {
            Map<YearMonth, List<ParcelaDaFatura>> porMes = new TreeMap<>(Comparator.reverseOrder());
            for (ParcelaDaFatura p : parcelas)
                porMes.computeIfAbsent(YearMonth.from(p.dataParcela()), _ -> new ArrayList<>()).add(p);
            return porMes.entrySet().stream()
                    .map(e -> {
                        LocalDate pagaEm = pagamentos.get(e.getKey());
                        return new FaturaDoCartao(e.getKey().getYear(), e.getKey().getMonthValue(),
                                e.getValue().stream().map(ParcelaDaFatura::valor).reduce(BigDecimal.ZERO, BigDecimal::add),
                                pagaEm != null, pagaEm, List.copyOf(e.getValue()));
                    })
                    .toList();
        }
    }

    @Schema(description = "Fatura não paga mais antiga de um cartão, com o total de todas as pessoas")
    public record FaturaEmAberto(@Schema(description = "Id do cartão") UUID cartaoId,
                                 @Schema(example = "2027") int ano,
                                 @Schema(description = "1 a 12", example = "1") int mes,
                                 @Schema(example = "1530.40") BigDecimal total,
                                 @Schema(description = "Dia em que vence; vazio se o cartão não tiver vencimento", example = "2027-01-05")
                                 LocalDate vencimento) {

        static FaturaEmAberto de(TotalDoCartaoNoMes t) {
            LocalDate vencimento = t.diaVencimento() == null ? null
                    : Competencias.vencimento(t.competencia().atDay(1), t.diaVencimento());
            return new FaturaEmAberto(t.cartaoId(), t.ano(), t.mes(), t.total(), vencimento);
        }
    }

    @Schema(description = "Marca a fatura do cartão num mês como paga ou não paga")
    public record SituacaoDaFaturaInput(@Schema(example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
                                        @NotNull(message = "Informe se a fatura está paga")
                                        Boolean paga,
                                        @Schema(description = "Data do pagamento (aaaa-mm-dd); vazio = hoje", example = "2026-12-10")
                                        LocalDate dataPagamento) {
    }

    @Schema(description = "Situação de pagamento da fatura do cartão num mês")
    public record SituacaoDaFatura(@Schema(example = "2026") int ano,
                                   @Schema(description = "1 a 12", example = "12") int mes,
                                   @Schema(example = "true") boolean paga,
                                   @Schema(example = "2026-12-10") LocalDate dataPagamento) {

        static SituacaoDaFatura paga(LocalDate competencia, LocalDate dataPagamento) {
            return new SituacaoDaFatura(competencia.getYear(), competencia.getMonthValue(), true, dataPagamento);
        }

        static SituacaoDaFatura naoPaga(LocalDate competencia) {
            return new SituacaoDaFatura(competencia.getYear(), competencia.getMonthValue(), false, null);
        }
    }
}

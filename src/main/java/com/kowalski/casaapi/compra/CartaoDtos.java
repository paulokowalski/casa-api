package com.kowalski.casaapi.compra;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class CartaoDtos {

    private CartaoDtos() {
    }

    @Schema(description = "Cartão de crédito usado nas compras")
    public record CartaoInput(@Schema(example = "NUBANK") String nome,
                              @Schema(description = "Dia em que vence a fatura (1 a 31); vazio = fatura fora da agenda", example = "10")
                              Integer diaVencimento) {
    }

    @Schema(description = "Cartão de crédito")
    public record CartaoResponse(UUID id, String nome, Integer diaVencimento,
                                 @Schema(description = "Quantas compras usam o cartão") long compras) {
    }

    @Schema(description = "Fatura do cartão num mês: as parcelas que vencem nele, de todas as pessoas")
    public record FaturaDoCartao(@Schema(example = "2026") int ano,
                                 @Schema(description = "1 a 12", example = "12") int mes,
                                 @Schema(example = "1530.40") BigDecimal total,
                                 List<ParcelaDaFatura> parcelas) {

        public static List<FaturaDoCartao> agrupar(List<ParcelaDaFatura> parcelas) {
            Map<YearMonth, List<ParcelaDaFatura>> porMes = new TreeMap<>(Comparator.reverseOrder());
            for (ParcelaDaFatura p : parcelas)
                porMes.computeIfAbsent(YearMonth.from(p.dataParcela()), _ -> new ArrayList<>()).add(p);
            return porMes.entrySet().stream()
                    .map(e -> new FaturaDoCartao(e.getKey().getYear(), e.getKey().getMonthValue(),
                            e.getValue().stream().map(ParcelaDaFatura::valor).reduce(BigDecimal.ZERO, BigDecimal::add),
                            List.copyOf(e.getValue())))
                    .toList();
        }
    }
}

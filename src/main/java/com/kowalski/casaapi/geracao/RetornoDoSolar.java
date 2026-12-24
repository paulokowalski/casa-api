package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;

public final class RetornoDoSolar {

    @Schema(description = "Economia e retorno do sistema solar; economia vazia sem tarifa, retorno vazio sem custo")
    public record RetornoSolar(
            @Schema(description = "Tarifa usada (R$ por kWh)", example = "0.95") BigDecimal tarifa,
            @Schema(description = "kWh do mês escolhido", example = "312.4") double kwhDoMes,
            @Schema(description = "kWh do ano do mês escolhido", example = "5812.3") double kwhDoAno,
            @Schema(description = "kWh desde a instalação até hoje", example = "7400.0") double kwhDesdeAInstalacao,
            @Schema(description = "kWh do mesmo mês no ano anterior", example = "420.0") Double kwhDoMesNoAnoPassado,
            @Schema(description = "Primeiro mês da conta (instalação ou primeiro mês com geração)", example = "2025-11")
            @JsonSerialize(using = ToStringSerializer.class) YearMonth desde,
            @Schema(description = "Economia do mês escolhido (R$)", example = "296.78") BigDecimal economiaDoMes,
            @Schema(description = "Economia do ano escolhido (R$)", example = "5521.69") BigDecimal economiaDoAno,
            @Schema(description = "Economia desde a instalação (R$)", example = "7030.00") BigDecimal economiaDesdeAInstalacao,
            @Schema(description = "Custo do sistema (R$)", example = "25000.00") BigDecimal custo,
            @Schema(description = "Fração do custo já devolvida", example = "0.28") Double devolvido,
            @Schema(description = "Meses que faltam para se pagar; 0 = já se pagou", example = "26") Integer mesesParaPagar) {
    }

    static final int MESES_DA_MEDIA = 12;

    private RetornoDoSolar() {
    }

    static RetornoSolar calcular(YearMonth hoje, YearMonth escolhido, Optional<BigDecimal> tarifa, Sistema sistema,
                                 SortedMap<YearMonth, Double> historico, SortedMap<YearMonth, Double> meses) {
        double kwhDoMes = meses.getOrDefault(escolhido, 0.0);
        double kwhDoAno = somar(meses, YearMonth.of(escolhido.getYear(), 1), YearMonth.of(escolhido.getYear(), 12));
        Optional<YearMonth> desde = desde(sistema, historico);
        double kwhDesde = desde.map(inicio -> somar(historico, inicio, hoje)).orElse(0.0);
        Optional<BigDecimal> economiaDesde = tarifa.map(t -> reais(kwhDesde, t));
        Optional<BigDecimal> custo = Optional.ofNullable(sistema.custo());
        Optional<Double> devolvido = custo.flatMap(c -> economiaDesde.map(e -> e.divide(c, 4, RoundingMode.HALF_UP).doubleValue()));
        Optional<Integer> mesesParaPagar = custo.flatMap(c -> economiaDesde.flatMap(e ->
                mesesParaPagar(c.subtract(e), mediaMensal(hoje, primeiroMesCompleto(sistema, desde), tarifa, historico))));
        return new RetornoSolar(tarifa.orElse(null), kwhDoMes, kwhDoAno, kwhDesde, meses.get(escolhido.minusYears(1)),
                desde.orElse(null), tarifa.map(t -> reais(kwhDoMes, t)).orElse(null),
                tarifa.map(t -> reais(kwhDoAno, t)).orElse(null), economiaDesde.orElse(null), custo.orElse(null),
                devolvido.orElse(null), mesesParaPagar.orElse(null));
    }

    private static Optional<YearMonth> desde(Sistema sistema, SortedMap<YearMonth, Double> meses) {
        if (sistema.instaladoEm() != null) return Optional.of(YearMonth.from(sistema.instaladoEm()));
        return meses.entrySet().stream().filter(m -> m.getValue() > 0).map(Map.Entry::getKey).findFirst();
    }

    private static Optional<YearMonth> primeiroMesCompleto(Sistema sistema, Optional<YearMonth> desde) {
        boolean instaladoNoDia1 = sistema.instaladoEm() != null && sistema.instaladoEm().getDayOfMonth() == 1;
        return desde.map(inicio -> instaladoNoDia1 ? inicio : inicio.plusMonths(1));
    }

    private static Optional<BigDecimal> mediaMensal(YearMonth hoje, Optional<YearMonth> primeiroCompleto,
                                                    Optional<BigDecimal> tarifa, SortedMap<YearMonth, Double> meses) {
        if (primeiroCompleto.isEmpty() || tarifa.isEmpty()) return Optional.empty();
        YearMonth inicio = primeiroCompleto.get().isAfter(hoje.minusMonths(MESES_DA_MEDIA))
                ? primeiroCompleto.get() : hoje.minusMonths(MESES_DA_MEDIA);
        long quantidade = inicio.until(hoje, ChronoUnit.MONTHS);
        if (quantidade <= 0) return Optional.empty();
        BigDecimal soma = reais(somar(meses, inicio, hoje.minusMonths(1)), tarifa.get());
        return Optional.of(soma.divide(BigDecimal.valueOf(quantidade), 4, RoundingMode.HALF_UP));
    }

    private static Optional<Integer> mesesParaPagar(BigDecimal restante, Optional<BigDecimal> media) {
        if (restante.signum() <= 0) return Optional.of(0);
        return media.filter(m -> m.signum() > 0).map(m -> restante.divide(m, 0, RoundingMode.CEILING).intValueExact());
    }

    private static double somar(SortedMap<YearMonth, Double> meses, YearMonth primeiro, YearMonth ultimo) {
        return meses.subMap(primeiro, ultimo.plusMonths(1)).values().stream().mapToDouble(Double::doubleValue).sum();
    }

    private static BigDecimal reais(double kwh, BigDecimal tarifa) {
        return BigDecimal.valueOf(kwh).multiply(tarifa).setScale(2, RoundingMode.HALF_UP);
    }
}

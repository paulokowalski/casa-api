package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ComSol;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ConsumoDaHora;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingDouble;
import static java.util.stream.Collectors.toList;

final class ConsumoComSol {

    private static final double WATTS_POR_KW = 1000;

    private ConsumoComSol() {
    }

    static List<ComSol> calcular(List<ConsumoDaHora> consumos, Map<LocalDateTime, Double> wattsGerados) {
        List<ConsumoDaHora> comGeracao = consumos.stream().filter(c -> wattsGerados.containsKey(c.hora())).toList();
        Map<LocalDateTime, Double> totalDaHora = comGeracao.stream()
                .collect(groupingBy(ConsumoDaHora::hora, summingDouble(ConsumoDaHora::kwh)));
        ToDoubleFunction<ConsumoDaHora> comSol =
                c -> c.kwh() * parteComSol(totalDaHora.get(c.hora()), wattsGerados.get(c.hora()) / WATTS_POR_KW);
        return comGeracao.stream().collect(groupingBy(ConsumoDaHora::aparelho, TreeMap::new, toList())).entrySet().stream()
                .map(ar -> new ComSol(ar.getKey(), soma(ar.getValue(), ConsumoDaHora::kwh), soma(ar.getValue(), comSol)))
                .toList();
    }

    private static double parteComSol(double consumido, double gerado) {
        return consumido == 0 ? 0 : Math.clamp(gerado / consumido, 0.0, 1.0);
    }

    private static double soma(List<ConsumoDaHora> consumos, ToDoubleFunction<ConsumoDaHora> valor) {
        return Math.round(consumos.stream().mapToDouble(valor).sum() * 100) / 100.0;
    }
}

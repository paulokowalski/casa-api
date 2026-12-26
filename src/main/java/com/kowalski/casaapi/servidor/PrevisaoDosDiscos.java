package com.kowalski.casaapi.servidor;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

final class PrevisaoDosDiscos {

    private static final int MINIMO_DE_DIAS_MEDIDOS = 7;

    private PrevisaoDosDiscos() {
    }

    record Medicao(String nome, LocalDate dia, long total, long usado, double pct) {

        long livre() {
            long capacidade = pct > 0 ? Math.round(usado * 100 / pct) : total;
            return Math.max(capacidade - usado, 0);
        }

        double crescimentoPorDiaAte(Medicao depois) {
            return (double) (depois.usado - usado) / ChronoUnit.DAYS.between(dia, depois.dia);
        }
    }

    static List<ServidorPrevisaoDiscoResponse> calcular(List<Medicao> medicoes, LocalDate hoje) {
        Map<String, List<Medicao>> porDisco = medicoes.stream()
                .collect(Collectors.groupingBy(Medicao::nome, LinkedHashMap::new, Collectors.toList()));
        return porDisco.values().stream().flatMap(doDisco -> prever(doDisco, hoje).stream()).toList();
    }

    private static Optional<ServidorPrevisaoDiscoResponse> prever(List<Medicao> doDisco, LocalDate hoje) {
        Medicao ultima = doDisco.getLast();
        List<Medicao> doMesmoTamanho = doDisco.stream().filter(m -> m.total() == ultima.total()).toList();
        if (ultima.dia().isBefore(hoje.minusDays(1)) || doMesmoTamanho.size() < MINIMO_DE_DIAS_MEDIDOS) return Optional.empty();
        long crescimento = (long) crescimentoMediano(doMesmoTamanho);
        return crescimento < 1 ? Optional.empty()
                : Optional.of(new ServidorPrevisaoDiscoResponse(ultima.nome(), crescimento, ultima.livre() / crescimento));
    }

    private static double crescimentoMediano(List<Medicao> medicoes) {
        List<Double> crescimentos = new ArrayList<>();
        for (int i = 0; i < medicoes.size(); i++) {
            for (Medicao depois : medicoes.subList(i + 1, medicoes.size())) {
                crescimentos.add(medicoes.get(i).crescimentoPorDiaAte(depois));
            }
        }
        return crescimentos.stream().sorted().skip(crescimentos.size() / 2).findFirst().orElseThrow();
    }
}

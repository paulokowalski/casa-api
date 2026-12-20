package com.kowalski.casaapi.conta;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.UUID;

final class LancamentosQueFaltam {

    private LancamentosQueFaltam() {
    }

    static List<ContaLancamento> de(List<Conta> contas, List<ContaLancamento> existentes,
                                    Map<UUID, NavigableMap<LocalDate, BigDecimal>> valoresReais, LocalDate de, LocalDate ate) {
        record ContaNoMes(UUID conta, LocalDate competencia) {
        }
        Set<ContaNoMes> jaGerados = new HashSet<>();
        existentes.forEach(l -> jaGerados.add(new ContaNoMes(l.getConta().getId(), l.getCompetencia())));

        List<ContaLancamento> novos = new ArrayList<>();
        for (Conta conta : contas) {
            LocalDate inicio = conta.getCompetenciaInicio().isAfter(de) ? conta.getCompetenciaInicio() : de;
            LocalDate fim = conta.fimOuSemFim().isBefore(ate) ? conta.fimOuSemFim() : ate;
            NavigableMap<LocalDate, BigDecimal> reais = valoresReais.getOrDefault(conta.getId(), Collections.emptyNavigableMap());
            for (LocalDate mes = inicio; !mes.isAfter(fim); mes = mes.plusMonths(1)) {
                if (!jaGerados.contains(new ContaNoMes(conta.getId(), mes))) {
                    Map.Entry<LocalDate, BigDecimal> anterior = conta.isValorVariavel() ? reais.lowerEntry(mes) : null;
                    novos.add(conta.lancamentoDe(mes, anterior == null ? null : anterior.getValue()));
                }
            }
        }
        return novos;
    }
}

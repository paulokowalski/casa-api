package com.kowalski.casaapi.agenda;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public enum Repeticao {
    NAO(null),
    SEMANAL(ChronoUnit.WEEKS),
    MENSAL(ChronoUnit.MONTHS),
    ANUAL(ChronoUnit.YEARS);

    private final ChronoUnit passo;

    Repeticao(ChronoUnit passo) {
        this.passo = passo;
    }

    public boolean repete() {
        return passo != null;
    }

    public List<LocalDate> ocorrencias(LocalDate primeira, LocalDate ultimaPermitida, LocalDate de, LocalDate ate) {
        if (!repete()) return primeira.isBefore(de) || primeira.isAfter(ate) ? List.of() : List.of(primeira);
        LocalDate limite = ultimaPermitida != null && ultimaPermitida.isBefore(ate) ? ultimaPermitida : ate;
        List<LocalDate> r = new ArrayList<>();
        for (long n = Math.max(0, passo.between(primeira, de) - 1); ; n++) {
            LocalDate d = primeira.plus(n, passo);
            if (d.isAfter(limite)) return r;
            if (!d.isBefore(de)) r.add(d);
        }
    }
}

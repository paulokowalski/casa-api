package com.kowalski.casaapi.conta;

import com.kowalski.casaapi.comum.Regra;

import java.time.LocalDate;
import java.util.Objects;

record PeriodoDaConta(LocalDate fim, Integer parcelaInicial, Integer totalParcelas) {

    static final int MAXIMO_DE_PARCELAS = 600;

    static PeriodoDaConta unico(DadosDaConta dados) {
        return new PeriodoDaConta(dados.inicio(), null, null);
    }

    static PeriodoDaConta recorrente(DadosDaConta dados) {
        Regra.exigir(dados.fim() == null || !dados.fim().isBefore(dados.inicio()), "O último mês deve ser depois do primeiro");
        return new PeriodoDaConta(dados.fim(), null, null);
    }

    static PeriodoDaConta parcelado(DadosDaConta dados, int antecipadas) {
        Regra.exigir(dados.totalParcelas() != null && dados.totalParcelas() >= 1, "Informe o total de parcelas");
        int inicial = Objects.requireNonNullElse(dados.parcelaInicial(), 1);
        int total = dados.totalParcelas();
        Regra.exigir(total <= MAXIMO_DE_PARCELAS, "O total de parcelas deve ser no máximo " + MAXIMO_DE_PARCELAS);
        Regra.exigir(inicial >= 1 && inicial <= total, "A parcela atual deve estar entre 1 e o total de parcelas");
        Regra.exigir(total - inicial >= antecipadas,
                "Esta conta tem " + antecipadas + " parcelas antecipadas: desfaça a antecipação antes de diminuir as parcelas");
        return new PeriodoDaConta(dados.inicio().plusMonths((long) total - inicial - antecipadas), inicial, total);
    }
}

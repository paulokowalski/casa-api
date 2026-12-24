package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.RotaConfigurada.DataDaViagem;
import com.kowalski.casaapi.passagens.RotaConfigurada.Periodo;

import java.time.LocalDate;
import java.util.List;

final class RotasDeTeste {

    static final String NOME = "Rota Teste";
    static final LocalDate HOJE = LocalDate.of(2026, 12, 24);

    private RotasDeTeste() {
    }

    static RotaConfigurada comIdas(LocalDate... idas) {
        return rota(true, List.of("AAA"), List.of("BBB"), List.of(idas).stream().map(i -> new DataDaViagem(i, null)).toList(), null);
    }

    static RotaConfigurada comPeriodo(LocalDate inicio, LocalDate fim, Integer passo, List<Integer> duracao, List<Integer> diasSemana) {
        return rota(true, List.of("AAA"), List.of("BBB"), null, new Periodo(inicio, fim, passo, duracao, diasSemana));
    }

    static RotaConfigurada rota(boolean ativa, List<String> origem, List<String> destino, List<DataDaViagem> datas, Periodo periodo) {
        return new RotaConfigurada(NOME, ativa, origem, destino, datas, periodo, true, null, 1, 25, 1, 0, 0, 0);
    }
}

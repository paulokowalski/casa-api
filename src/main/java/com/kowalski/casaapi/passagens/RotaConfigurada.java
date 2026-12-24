package com.kowalski.casaapi.passagens;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.kowalski.casaapi.comum.Regra;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record RotaConfigurada(
        String nome,
        Boolean ativa,
        List<String> origem,
        List<String> destino,
        List<DataDaViagem> datas,
        Periodo janela,
        Boolean somenteIda,
        Integer precoAlvo,
        Integer maxEscalas,
        Integer quedaPct,
        Integer adultos,
        Integer criancas,
        Integer bebesAssento,
        Integer bebesColo) {

    private static final int QUEDA_PADRAO_PCT = 25;

    public RotaConfigurada {
        ativa = ativa == null || ativa;
        somenteIda = Boolean.TRUE.equals(somenteIda);
        datas = datas == null ? List.of() : List.copyOf(datas);
        quedaPct = Objects.requireNonNullElse(quedaPct, QUEDA_PADRAO_PCT);
        adultos = Objects.requireNonNullElse(adultos, 1);
        criancas = Objects.requireNonNullElse(criancas, 0);
        bebesAssento = Objects.requireNonNullElse(bebesAssento, 0);
        bebesColo = Objects.requireNonNullElse(bebesColo, 0);
    }

    public record DataDaViagem(@JsonFormat(pattern = "yyyy-MM-dd") LocalDate ida,
                               @JsonFormat(pattern = "yyyy-MM-dd") LocalDate volta) {
    }

    public record Periodo(@JsonFormat(pattern = "yyyy-MM-dd") LocalDate inicio,
                          @JsonFormat(pattern = "yyyy-MM-dd") LocalDate fim,
                          Integer passoDias,
                          @JsonInclude(JsonInclude.Include.NON_NULL) List<Integer> duracao,
                          @JsonInclude(JsonInclude.Include.NON_NULL) List<Integer> diasSemana) {

        private static final int PASSO_PADRAO_DIAS = 1;

        public Periodo {
            passoDias = passoDias == null ? PASSO_PADRAO_DIAS : Math.max(PASSO_PADRAO_DIAS, passoDias);
        }
    }

    void exigirDatasFuturas(LocalDate hoje) {
        exigirDatasFuturasOuConhecidas(hoje, List.of(), List.of());
    }

    void exigirDatasNovasNoFuturo(LocalDate hoje, RotaConfigurada atual) {
        exigirDatasFuturasOuConhecidas(hoje, atual.idas(), atual.fimDoPeriodo());
    }

    boolean buscaOMesmoPrecoQue(RotaConfigurada outra) {
        return adultos.equals(outra.adultos) && criancas.equals(outra.criancas) && bebesAssento.equals(outra.bebesAssento)
                && bebesColo.equals(outra.bebesColo) && Objects.equals(maxEscalas, outra.maxEscalas);
    }

    private void exigirDatasFuturasOuConhecidas(LocalDate hoje, List<LocalDate> idasConhecidas, List<LocalDate> fimConhecido) {
        Regra.exigir(idas().stream().allMatch(ida -> ida.isAfter(hoje) || idasConhecidas.contains(ida)),
                "A ida precisa ser depois de hoje");
        Regra.exigir(fimDoPeriodo().stream().allMatch(fim -> fim.isAfter(hoje) || fimConhecido.contains(fim)),
                "O período precisa terminar depois de hoje");
    }

    private List<LocalDate> idas() {
        return datas.stream().map(DataDaViagem::ida).toList();
    }

    private List<LocalDate> fimDoPeriodo() {
        return janela == null ? List.of() : List.of(janela.fim());
    }
}

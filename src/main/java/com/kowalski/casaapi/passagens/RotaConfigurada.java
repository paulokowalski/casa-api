package com.kowalski.casaapi.passagens;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

public record RotaConfigurada(
        String nome,
        boolean ativa,
        List<String> origem,
        List<String> destino,
        List<DataDaViagem> datas,
        Periodo janela,
        boolean somenteIda,
        Integer precoAlvo,
        Integer maxEscalas,
        int quedaPct,
        int adultos,
        int criancas,
        int bebesAssento,
        int bebesColo) {

    public record DataDaViagem(@JsonFormat(pattern = "yyyy-MM-dd") LocalDate ida,
                               @JsonFormat(pattern = "yyyy-MM-dd") LocalDate volta) {
    }

    public record Periodo(@JsonFormat(pattern = "yyyy-MM-dd") LocalDate inicio,
                          @JsonFormat(pattern = "yyyy-MM-dd") LocalDate fim,
                          int passoDias,
                          @JsonInclude(JsonInclude.Include.NON_NULL) List<Integer> duracao,
                          @JsonInclude(JsonInclude.Include.NON_NULL) List<Integer> diasSemana) {
    }
}

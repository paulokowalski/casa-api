package com.kowalski.casaapi.geracao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingDouble;

@Service
@RequiredArgsConstructor
public class GeracaoService {

    private final FonteGeracaoHomeAssistant fonte;
    private final Clock relogio;

    public GeracaoDiariaResponse doDia(LocalDate dia) {
        return fonte.doDia(dia);
    }

    public GeracaoMensalResponse doMes(int ano, int mes) {
        YearMonth competencia = YearMonth.of(ano, mes);
        LocalTime agora = LocalTime.now(relogio);
        var dias = fonte.totaisPorDia(competencia.atDay(1), competencia.atEndOfMonth()).entrySet().stream()
                .map(d -> new GeracaoResponse(d.getValue(), LocalDateTime.of(d.getKey(), agora)))
                .toList();
        return new GeracaoMensalResponse(dias, Year.of(ano), Month.of(mes));
    }

    public List<GeracaoMesAnoResponse> doAno(int ano) {
        Year year = Year.of(ano);
        Map<Month, Double> totalPorMes = fonte.totaisPorDia(year.atDay(1), year.atMonth(12).atEndOfMonth())
                .entrySet().stream()
                .collect(groupingBy(d -> d.getKey().getMonth(), TreeMap::new, summingDouble(Map.Entry::getValue)));
        return totalPorMes.entrySet().stream()
                .map(e -> new GeracaoMesAnoResponse(e.getKey(), year, e.getValue()))
                .toList();
    }
}

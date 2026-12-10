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
    private final GeracaoSolarMensalRepository importadas;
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
        LocalDate inicio = year.atDay(1);
        LocalDate fim = year.atMonth(12).atEndOfMonth();
        Map<Month, Double> totalPorMes = fonte.totaisPorDia(inicio, fim).entrySet().stream()
                .collect(groupingBy(d -> d.getKey().getMonth(), TreeMap::new, summingDouble(Map.Entry::getValue)));
        importadas.findByMesBetweenOrderByMes(inicio, fim)
                .forEach(m -> totalPorMes.merge(m.getMes().getMonth(), m.getEnergiaKwh().doubleValue(), Math::max));
        return totalPorMes.entrySet().stream()
                .map(e -> new GeracaoMesAnoResponse(e.getKey(), year, e.getValue()))
                .toList();
    }
}

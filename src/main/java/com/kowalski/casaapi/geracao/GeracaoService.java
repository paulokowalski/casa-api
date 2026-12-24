package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingDouble;
import static java.util.stream.Collectors.toMap;

@Service
@RequiredArgsConstructor
public class GeracaoService {

    private final FonteGeracaoHomeAssistant fonte;
    private final GeracaoSolarMensalRepository importadas;
    private final Clock relogio;

    public GeracaoDiariaResponse doDia(LocalDate dia) {
        return fonte.doDia(dia);
    }

    public SortedMap<LocalDateTime, Double> potenciaPorHora(LocalDate de, LocalDate ate) {
        return fonte.potenciaPorHora(de, ate);
    }

    public SaudeDoSolar.SaudeSolar saude() {
        LocalDateTime agora = LocalDateTime.now(relogio);
        LocalDate ontem = agora.toLocalDate().minusDays(1);
        Instant desdeOntem = ontem.atStartOfDay(relogio.getZone()).toInstant();
        return SaudeDoSolar.avaliar(agora, fonte.ultimaLeituraDePotencia(desdeOntem),
                fonte.totaisPorDia(ontem.minusDays(SaudeDoSolar.DIAS_DO_HISTORICO - 1L), ontem),
                fonte.totaisDeConferenciaPorDia(ontem.minusDays(SaudeDoSolar.DIAS_DE_DISCORDANCIA - 1L), ontem));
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

    @Transactional
    public List<GeracaoMesAnoResponse> importarRelatorioAnual(RelatorioAnual relatorio) {
        SortedMap<YearMonth, BigDecimal> producao = relatorio.producaoPorCompetencia();
        YearMonth mesAtual = YearMonth.now(relogio);
        if (producao.lastKey().isAfter(mesAtual))
            throw new RegraDeNegocioException("O relatório tem produção em um mês que ainda não chegou: " + producao.lastKey());
        Instant agora = relogio.instant();
        Map<YearMonth, GeracaoSolarMensal> existentes = importadas
                .findAllById(producao.keySet().stream().map(m -> m.atDay(1)).toList()).stream()
                .collect(toMap(GeracaoSolarMensal::competencia, Function.identity()));
        producao.forEach((mes, kwh) -> {
            if (existentes.containsKey(mes)) existentes.get(mes).atualizar(kwh, agora);
            else importadas.save(GeracaoSolarMensal.nova(mes, kwh, agora));
        });
        return producao.entrySet().stream()
                .map(e -> new GeracaoMesAnoResponse(e.getKey().getMonth(), relatorio.ano(), e.getValue().doubleValue()))
                .toList();
    }
}

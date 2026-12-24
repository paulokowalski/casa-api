package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.HistoricoHomeAssistant.Leitura;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

@RequiredArgsConstructor
class FonteGeracaoHomeAssistant {

    private static final Duration UMA_HORA = Duration.ofHours(1);

    private final HistoricoHomeAssistant historico;
    private final GeracaoProperties sensores;
    private final Clock relogio;

    GeracaoDiariaResponse doDia(LocalDate dia) {
        Instant inicio = inicioDe(dia);
        Instant fim = inicioDe(dia.plusDays(1));
        var potencias = historico.estados(sensores.sensorPotencia(), inicio, fim);
        if (potencias.isEmpty()) potencias = historico.mediasPorHora(sensores.sensorPotencia(), inicio, fim);
        var valores = potencias.stream()
                .map(l -> new GeracaoResponse(l.valor(), LocalDateTime.ofInstant(l.momento(), relogio.getZone())))
                .toList();
        return new GeracaoDiariaResponse(valores, totalDoDia(dia).orElse(null));
    }

    SortedMap<LocalDate, Double> totaisPorDia(LocalDate inicio, LocalDate fim) {
        TreeMap<LocalDate, Double> totais = ultimoValorPorDia(sensores.sensorEnergia(), inicio, fim);
        LocalDate hoje = LocalDate.now(relogio);
        if (!hoje.isBefore(inicio) && !hoje.isAfter(fim)) totalDoDia(hoje).ifPresent(total -> totais.put(hoje, total));
        return totais;
    }

    SortedMap<LocalDate, Double> totaisDeConferenciaPorDia(LocalDate inicio, LocalDate fim) {
        return ultimoValorPorDia(sensores.sensorEnergiaConferencia(), inicio, fim);
    }

    Optional<LocalDateTime> ultimaLeituraDePotencia(Instant desde) {
        var leituras = historico.estados(sensores.sensorPotencia(), desde, relogio.instant());
        if (leituras.isEmpty()) return Optional.empty();
        return Optional.of(LocalDateTime.ofInstant(leituras.getLast().momento(), relogio.getZone()));
    }

    private TreeMap<LocalDate, Double> ultimoValorPorDia(String sensor, LocalDate inicio, LocalDate fim) {
        TreeMap<LocalDate, List<Leitura>> leiturasPorDia = historico
                .estadosPorHora(sensor, inicioDe(inicio), inicioDe(fim.plusDays(1))).stream()
                .collect(groupingBy(this::diaDe, TreeMap::new, toList()));
        TreeMap<LocalDate, Double> totais = new TreeMap<>();
        Optional<Double> vespera = Optional.empty();
        for (var dia : leiturasPorDia.entrySet()) {
            var geradas = semSobraDaVespera(dia.getValue(), vespera);
            totais.put(dia.getKey(), geradas.isEmpty() ? 0.0 : geradas.getLast().valor());
            vespera = ultimo(dia.getValue());
        }
        return totais;
    }

    SortedMap<LocalDateTime, Double> potenciaPorHora(LocalDate inicio, LocalDate fim) {
        return historico.mediasPorHora(sensores.sensorPotencia(), inicioDe(inicio), inicioDe(fim.plusDays(1))).stream()
                .collect(toMap(l -> LocalDateTime.ofInstant(l.momento(), relogio.getZone()), Leitura::valor,
                        (_, depois) -> depois, TreeMap::new));
    }

    private Optional<Double> totalDoDia(LocalDate dia) {
        Instant inicio = inicioDe(dia);
        Instant fim = inicioDe(dia.plusDays(1));
        var leituras = historico.estados(sensores.sensorEnergia(), inicio, fim);
        if (leituras.isEmpty()) leituras = historico.estadosPorHora(sensores.sensorEnergia(), inicio, fim);
        if (leituras.isEmpty()) return Optional.empty();
        var geradas = semSobraDaVespera(leituras, sobraDaVespera(inicio));
        return Optional.of(geradas.isEmpty() ? 0.0 : geradas.getLast().valor());
    }

    private Optional<Double> sobraDaVespera(Instant inicioDoDia) {
        return ultimo(historico.estadosPorHora(sensores.sensorEnergia(), inicioDoDia.minus(UMA_HORA), inicioDoDia));
    }

    private static List<Leitura> semSobraDaVespera(List<Leitura> leituras, Optional<Double> vespera) {
        if (vespera.isEmpty()) return leituras;
        double valorDaVespera = vespera.get();
        return leituras.stream().dropWhile(l -> Double.compare(l.valor(), valorDaVespera) == 0).toList();
    }

    private static Optional<Double> ultimo(List<Leitura> leituras) {
        return leituras.isEmpty() ? Optional.empty() : Optional.of(leituras.getLast().valor());
    }

    private Instant inicioDe(LocalDate dia) {
        return dia.atStartOfDay(relogio.getZone()).toInstant();
    }

    private LocalDate diaDe(Leitura leitura) {
        return LocalDate.ofInstant(leitura.momento(), relogio.getZone());
    }
}

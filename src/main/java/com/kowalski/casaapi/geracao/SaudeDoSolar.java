package com.kowalski.casaapi.geracao;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.SortedMap;
import java.util.stream.IntStream;

public final class SaudeDoSolar {

    public enum TipoAlertaSolar {
        SEM_DADOS(true), SEM_GERACAO(true), RENDENDO_POUCO(false), MEDIDORES_DISCORDAM(false);

        private final boolean urgente;

        TipoAlertaSolar(boolean urgente) {
            this.urgente = urgente;
        }

        public boolean urgente() {
            return urgente;
        }
    }

    public enum SituacaoSolar { OK, ATENCAO, PROBLEMA }

    public record AlertaSolar(TipoAlertaSolar tipo, String titulo, String detalhe) {
    }

    public record SaudeSolar(SituacaoSolar situacao, List<AlertaSolar> alertas, LocalDateTime ultimaLeitura) {
    }

    static final LocalTime INICIO_DO_SOL = LocalTime.of(9, 0);
    static final LocalTime FIM_DO_SOL = LocalTime.of(16, 0);
    static final Duration SILENCIO_MAXIMO = Duration.ofMinutes(60);
    static final double GERACAO_MINIMA_KWH = 0.5;
    static final int DIAS_RENDENDO_POUCO = 3;
    static final int DIAS_DO_NORMAL = 30;
    static final int DIAS_MINIMOS_DO_NORMAL = 10;
    static final double FRACAO_DO_NORMAL = 0.4;
    static final int DIAS_DE_DISCORDANCIA = 2;
    static final double LEITURA_MINIMA_KWH = 2;
    static final double DISCORDANCIA_MAXIMA = 0.15;
    static final int DIAS_DO_HISTORICO = DIAS_RENDENDO_POUCO + DIAS_DO_NORMAL;

    private static final Locale BRASIL = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH'h'mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private SaudeDoSolar() {
    }

    static SaudeSolar avaliar(LocalDateTime agora, Optional<LocalDateTime> ultimaLeitura,
                              SortedMap<LocalDate, Double> totais, SortedMap<LocalDate, Double> conferencia) {
        LocalDate ontem = agora.toLocalDate().minusDays(1);
        List<AlertaSolar> alertas = new ArrayList<>();
        semDados(agora, ultimaLeitura).ifPresent(alertas::add);
        semGeracao(ontem, totais).ifPresent(alertas::add);
        rendendoPouco(ontem, totais).ifPresent(alertas::add);
        medidoresDiscordam(ontem, totais, conferencia).ifPresent(alertas::add);
        return new SaudeSolar(situacao(alertas), List.copyOf(alertas), ultimaLeitura.orElse(null));
    }

    private static SituacaoSolar situacao(List<AlertaSolar> alertas) {
        if (alertas.stream().anyMatch(a -> a.tipo().urgente())) return SituacaoSolar.PROBLEMA;
        return alertas.isEmpty() ? SituacaoSolar.OK : SituacaoSolar.ATENCAO;
    }

    private static Optional<AlertaSolar> semDados(LocalDateTime agora, Optional<LocalDateTime> ultimaLeitura) {
        LocalTime hora = agora.toLocalTime();
        if (hora.isBefore(INICIO_DO_SOL) || !hora.isBefore(FIM_DO_SOL)) return Optional.empty();
        if (ultimaLeitura.isPresent() && Duration.between(ultimaLeitura.get(), agora).compareTo(SILENCIO_MAXIMO) <= 0)
            return Optional.empty();
        return Optional.of(new AlertaSolar(TipoAlertaSolar.SEM_DADOS, "O inversor parou de mandar dados",
                ultimaLeitura.map(u -> detalheDaUltimaLeitura(u, agora.toLocalDate())).orElse("Nenhuma leitura recente.")));
    }

    private static String detalheDaUltimaLeitura(LocalDateTime ultima, LocalDate hoje) {
        if (ultima.toLocalDate().equals(hoje)) return "Última leitura às " + HORA.format(ultima) + ".";
        return "Última leitura em " + DIA.format(ultima) + " às " + HORA.format(ultima) + ".";
    }

    private static Optional<AlertaSolar> semGeracao(LocalDate ontem, SortedMap<LocalDate, Double> totais) {
        boolean temHistorico = !totais.subMap(ontem.minusDays(DIAS_DO_HISTORICO - 1L), ontem.plusDays(1)).isEmpty();
        double gerado = totais.getOrDefault(ontem, 0.0);
        if (!temHistorico || gerado >= GERACAO_MINIMA_KWH) return Optional.empty();
        return Optional.of(new AlertaSolar(TipoAlertaSolar.SEM_GERACAO, "Ontem os painéis não geraram",
                "Foram " + kwh(gerado) + " kWh. Confira o inversor e o disjuntor."));
    }

    private static Optional<AlertaSolar> rendendoPouco(LocalDate ontem, SortedMap<LocalDate, Double> totais) {
        List<Double> ultimos = IntStream.range(0, DIAS_RENDENDO_POUCO).mapToObj(i -> totais.get(ontem.minusDays(i))).toList();
        if (ultimos.contains(null)) return Optional.empty();
        LocalDate fimDoNormal = ontem.minusDays(DIAS_RENDENDO_POUCO - 1L);
        List<Double> normais = totais.subMap(fimDoNormal.minusDays(DIAS_DO_NORMAL), fimDoNormal).values().stream()
                .sorted().toList();
        if (normais.size() < DIAS_MINIMOS_DO_NORMAL) return Optional.empty();
        double normal = mediana(normais);
        if (ultimos.stream().anyMatch(kwh -> kwh >= normal * FRACAO_DO_NORMAL)) return Optional.empty();
        return Optional.of(new AlertaSolar(TipoAlertaSolar.RENDENDO_POUCO, "Os painéis estão rendendo pouco",
                "Há %d dias gerando menos de %d%% do normal para a época (normal: %s kWh por dia)."
                        .formatted(DIAS_RENDENDO_POUCO, Math.round(FRACAO_DO_NORMAL * 100), kwh(normal))));
    }

    private static double mediana(List<Double> ordenados) {
        int meio = ordenados.size() / 2;
        return ordenados.size() % 2 == 1 ? ordenados.get(meio) : (ordenados.get(meio - 1) + ordenados.get(meio)) / 2;
    }

    private static Optional<AlertaSolar> medidoresDiscordam(LocalDate ontem, SortedMap<LocalDate, Double> totais,
                                                            SortedMap<LocalDate, Double> conferencia) {
        boolean todosDiscordam = IntStream.range(0, DIAS_DE_DISCORDANCIA)
                .mapToObj(ontem::minusDays)
                .allMatch(dia -> discordam(totais.get(dia), conferencia.get(dia)));
        if (!todosDiscordam) return Optional.empty();
        return Optional.of(new AlertaSolar(TipoAlertaSolar.MEDIDORES_DISCORDAM, "Os medidores da geração discordam",
                "Ontem: " + kwh(totais.get(ontem)) + " e " + kwh(conferencia.get(ontem)) + " kWh."));
    }

    private static boolean discordam(Double principal, Double conferencia) {
        if (principal == null || conferencia == null) return false;
        if (principal <= LEITURA_MINIMA_KWH || conferencia <= LEITURA_MINIMA_KWH) return false;
        return Math.abs(principal - conferencia) > Math.max(principal, conferencia) * DISCORDANCIA_MAXIMA;
    }

    private static String kwh(double valor) {
        return String.format(BRASIL, "%.1f", valor);
    }
}

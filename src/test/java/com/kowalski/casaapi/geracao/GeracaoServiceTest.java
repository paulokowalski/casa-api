package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RelogioConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeracaoServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);
    private static final LocalDate HOJE = LocalDate.now(RELOGIO);

    private final FonteGeracaoHomeAssistant fonte = mock(FonteGeracaoHomeAssistant.class);
    private final GeracaoSolarMensalRepository importadas = mock(GeracaoSolarMensalRepository.class);
    private final GeracaoService service = new GeracaoService(fonte, importadas, RELOGIO);

    private static TreeMap<LocalDate, Double> totais(Object... diaEValor) {
        var mapa = new TreeMap<LocalDate, Double>();
        for (int i = 0; i < diaEValor.length; i += 2) mapa.put((LocalDate) diaEValor[i], (Double) diaEValor[i + 1]);
        return mapa;
    }

    @Test
    void diaVemDaFonte() {
        var esperado = new GeracaoDiariaResponse(List.of(), 4.2);
        when(fonte.doDia(HOJE)).thenReturn(esperado);

        assertThat(service.doDia(HOJE)).isSameAs(esperado);
    }

    @Test
    void mensalConsultaDoPrimeiroAoUltimoDiaDoMes() {
        when(fonte.totaisPorDia(LocalDate.of(2025, 2, 1), LocalDate.of(2025, 2, 28)))
                .thenReturn(totais(LocalDate.of(2025, 2, 1), 10.5, LocalDate.of(2025, 2, 2), 12.0));

        GeracaoMensalResponse r = service.doMes(2025, 2);

        assertThat(r.ano()).isEqualTo(Year.of(2025));
        assertThat(r.mes()).isEqualTo(Month.FEBRUARY);
        assertThat(r.valores()).extracting(v -> v.valor(), v -> v.data().toLocalDate())
                .containsExactly(tuple(10.5, LocalDate.of(2025, 2, 1)), tuple(12.0, LocalDate.of(2025, 2, 2)));
    }

    @Test
    void anualSomaPorMesEmOrdemDeJaneiroADezembro() {
        when(fonte.totaisPorDia(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31))).thenReturn(totais(
                LocalDate.of(2025, 12, 1), 9.0, LocalDate.of(2025, 1, 1), 1.0, LocalDate.of(2025, 1, 2), 2.5,
                LocalDate.of(2025, 2, 1), 4.0));

        List<GeracaoMesAnoResponse> r = service.doAno(2025);

        assertThat(r).extracting(GeracaoMesAnoResponse::month, GeracaoMesAnoResponse::year, GeracaoMesAnoResponse::value)
                .containsExactly(tuple(Month.JANUARY, Year.of(2025), 3.5), tuple(Month.FEBRUARY, Year.of(2025), 4.0),
                        tuple(Month.DECEMBER, Year.of(2025), 9.0));
    }

    @Test
    void anualUsaOMaiorValorEntreOHomeAssistantEORelatorioImportado() {
        when(fonte.totaisPorDia(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31))).thenReturn(totais(
                LocalDate.of(2025, 11, 18), 20.0, LocalDate.of(2025, 11, 19), 22.0, LocalDate.of(2025, 12, 1), 25.0));
        when(importadas.findByMesBetweenOrderByMes(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31))).thenReturn(List.of(
                importada(YearMonth.of(2025, 3), "410.20"), importada(YearMonth.of(2025, 11), "480.00"),
                importada(YearMonth.of(2025, 12), "10.00")));

        List<GeracaoMesAnoResponse> r = service.doAno(2025);

        assertThat(r).extracting(GeracaoMesAnoResponse::month, GeracaoMesAnoResponse::value)
                .containsExactly(tuple(Month.MARCH, 410.2), tuple(Month.NOVEMBER, 480.0), tuple(Month.DECEMBER, 25.0));
    }

    @Test
    void importarGravaOsMesesNovosEAtualizaOsQueJaExistiam() {
        var marco = importada(YearMonth.of(2024, 3), "1.00");
        when(importadas.findAllById(any())).thenReturn(List.of(marco));

        List<GeracaoMesAnoResponse> r = service.importarRelatorioAnual(relatorio("2024", "100.0", "110.5", "120.00", "130", "140", "150", "160", "170", "180", "190", "200", "210"));

        assertThat(r).hasSize(12).first().extracting(GeracaoMesAnoResponse::month, GeracaoMesAnoResponse::year,
                GeracaoMesAnoResponse::value).containsExactly(Month.JANUARY, Year.of(2024), 100.0);
        assertThat(marco.getEnergiaKwh()).isEqualByComparingTo("120.00");
        assertThat(marco.getImportadoEm()).isEqualTo(RELOGIO.instant());
        verify(importadas, times(11)).save(any(GeracaoSolarMensal.class));
    }

    @Test
    void importarRecusaProducaoEmMesQueAindaNaoChegou() {
        var relatorio = relatorio("2026", "1", "1", "1", "1", "1", "1", "1", "1", "1", "1", "1", "1");

        assertThatThrownBy(() -> service.importarRelatorioAnual(relatorio))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("2026-12");
        verify(importadas, never()).save(any());
    }

    @Test
    void importarAceitaOAnoCorrenteAteOMesAtual() {
        when(importadas.findAllById(any())).thenReturn(List.of());
        var relatorio = relatorio("2026", "1", "1", "1", "1", "1", "1", "1", "1", "1", "1", "1", "0");

        assertThat(service.importarRelatorioAnual(relatorio)).hasSize(11);
    }

    private static RelatorioAnual relatorio(String ano, String... meses) {
        var campos = new java.util.HashMap<String, String>();
        campos.put("ano", ano);
        for (int i = 0; i < meses.length; i++) campos.put(String.valueOf(i + 1), meses[i]);
        return RelatorioAnual.de(campos);
    }

    private static GeracaoSolarMensal importada(YearMonth mes, String kwh) {
        return GeracaoSolarMensal.nova(mes, new BigDecimal(kwh), Instant.EPOCH);
    }

    @Test
    void saudeAvaliaOsDiasCompletosAConferenciaEAUltimaLeitura() {
        LocalDate ontem = HOJE.minusDays(1);
        Instant desdeOntem = ontem.atStartOfDay(RelogioConfig.FUSO_DA_CASA).toInstant();
        var normais = new TreeMap<LocalDate, Double>();
        for (int i = 1; i <= 33; i++) normais.put(HOJE.minusDays(i), 18.0);
        when(fonte.totaisPorDia(HOJE.minusDays(33), ontem)).thenReturn(normais);
        when(fonte.totaisDeConferenciaPorDia(HOJE.minusDays(2), ontem))
                .thenReturn(totais(HOJE.minusDays(2), 10.0, ontem, 10.0));
        when(fonte.ultimaLeituraDePotencia(desdeOntem)).thenReturn(Optional.of(HOJE.atTime(11, 55)));

        SaudeDoSolar.SaudeSolar saude = service.saude();

        assertThat(saude.situacao()).isEqualTo(SaudeDoSolar.SituacaoSolar.ATENCAO);
        assertThat(saude.alertas()).extracting(SaudeDoSolar.AlertaSolar::tipo)
                .containsExactly(SaudeDoSolar.TipoAlertaSolar.MEDIDORES_DISCORDAM);
        assertThat(saude.ultimaLeitura()).isEqualTo(HOJE.atTime(11, 55));
    }
}

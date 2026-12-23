package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.geracao.HistoricoHomeAssistant.Leitura;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FonteGeracaoHomeAssistantTest {

    private static final ZoneId FUSO = RelogioConfig.FUSO_DA_CASA;
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), FUSO);
    private static final LocalDate HOJE = LocalDate.now(RELOGIO);
    private static final String ENERGIA = "sensor.energia";
    private static final String POTENCIA = "sensor.potencia";

    private final HistoricoHomeAssistant historico = mock(HistoricoHomeAssistant.class);
    private final FonteGeracaoHomeAssistant fonte =
            new FonteGeracaoHomeAssistant(historico, new GeracaoProperties(ENERGIA, POTENCIA), RELOGIO);

    private static Instant as(LocalDate dia, int hora) {
        return dia.atTime(hora, 0).atZone(FUSO).toInstant();
    }

    private static Leitura leitura(LocalDate dia, int hora, double valor) {
        return new Leitura(as(dia, hora), valor);
    }

    @Test
    void potenciaPorHoraVemDasEstatisticasNoFusoDaCasa() {
        LocalDate ontem = HOJE.minusDays(1);
        when(historico.mediasPorHora(POTENCIA, as(ontem, 0), as(HOJE.plusDays(1), 0)))
                .thenReturn(List.of(leitura(ontem, 23, 0), leitura(HOJE, 11, 1800)));

        assertThat(fonte.potenciaPorHora(ontem, HOJE))
                .containsExactly(entry(ontem.atTime(23, 0), 0.0), entry(HOJE.atTime(11, 0), 1800.0));
    }

    @Test
    void diaConsultaDaMeiaNoiteAteAMeiaNoiteSeguinteNoFusoDaCasa() {
        LocalDate dia = LocalDate.of(2026, 11, 20);
        when(historico.estados(POTENCIA, as(dia, 0), as(dia.plusDays(1), 0))).thenReturn(List.of(leitura(dia, 12, 3100)));
        when(historico.estados(ENERGIA, as(dia, 0), as(dia.plusDays(1), 0))).thenReturn(List.of(leitura(dia, 12, 9.0)));

        GeracaoDiariaResponse r = fonte.doDia(dia);

        assertThat(r.valores()).extracting(GeracaoResponse::valor, GeracaoResponse::data)
                .containsExactly(tuple(3100.0, dia.atTime(12, 0)));
        assertThat(r.geracao()).isEqualTo(9.0);
    }

    @Test
    void totalDoDiaEAUltimaLeituraENaoAMaiorQueSobraDaVespera() {
        LocalDate dia = LocalDate.of(2026, 11, 20);
        when(historico.estados(eq(ENERGIA), any(), any())).thenReturn(List.of(
                leitura(dia, 1, 30.0), leitura(dia, 7, 0.0), leitura(dia, 18, 12.5)));

        assertThat(fonte.doDia(dia).geracao()).isEqualTo(12.5);
    }

    @Test
    void madrugadaAntesDeOInversorLigarMarcaZeroENaoOTotalDeOntem() {
        LocalDate ontem = HOJE.minusDays(1);
        when(historico.estadosPorHora(ENERGIA, as(ontem, 23), as(HOJE, 0))).thenReturn(List.of(leitura(ontem, 23, 14.7)));
        when(historico.estadosPorHora(ENERGIA, as(HOJE, 0), as(HOJE.plusDays(1), 0)))
                .thenReturn(List.of(leitura(HOJE, 0, 14.7), leitura(HOJE, 1, 14.7), leitura(HOJE, 2, 14.7)));

        assertThat(fonte.doDia(HOJE).geracao()).isEqualTo(0.0);
    }

    @Test
    void estadoRepetidoDeOntemNaMadrugadaNaoContaEOQueVemDepoisDoZeroConta() {
        LocalDate ontem = HOJE.minusDays(1);
        when(historico.estadosPorHora(ENERGIA, as(ontem, 23), as(HOJE, 0))).thenReturn(List.of(leitura(ontem, 23, 14.7)));
        when(historico.estados(ENERGIA, as(HOJE, 0), as(HOJE.plusDays(1), 0)))
                .thenReturn(List.of(leitura(HOJE, 0, 14.7)))
                .thenReturn(List.of(leitura(HOJE, 0, 14.7), leitura(HOJE, 6, 0.0), leitura(HOJE, 9, 1.2)));

        assertThat(fonte.doDia(HOJE).geracao()).isEqualTo(0.0);
        assertThat(fonte.doDia(HOJE).geracao()).isEqualTo(1.2);
    }

    @Test
    void semEstadosUsaAMediaEOTotalDasEstatisticasPorHora() {
        LocalDate dia = LocalDate.of(2026, 1, 5);
        when(historico.mediasPorHora(eq(POTENCIA), any(), any())).thenReturn(List.of(leitura(dia, 11, 2500)));
        when(historico.estadosPorHora(eq(ENERGIA), any(), any())).thenReturn(List.of(leitura(dia, 22, 18.0), leitura(dia, 23, 18.4)));

        GeracaoDiariaResponse r = fonte.doDia(dia);

        assertThat(r.valores()).extracting(GeracaoResponse::valor).containsExactly(2500.0);
        assertThat(r.geracao()).isEqualTo(18.4);
    }

    @Test
    void totaisPorDiaFicamComAUltimaHoraDeCadaDiaEHojeVemDosEstados() {
        LocalDate ontem = HOJE.minusDays(1);
        when(historico.estadosPorHora(ENERGIA, as(HOJE.withDayOfMonth(1), 0), as(HOJE.plusMonths(1).withDayOfMonth(1), 0)))
                .thenReturn(List.of(leitura(ontem, 10, 4.0), leitura(ontem, 23, 20.0), leitura(HOJE, 10, 3.0)));
        when(historico.estados(ENERGIA, as(HOJE, 0), as(HOJE.plusDays(1), 0))).thenReturn(List.of(leitura(HOJE, 11, 5.5)));

        var totais = fonte.totaisPorDia(HOJE.withDayOfMonth(1), HOJE.withDayOfMonth(HOJE.lengthOfMonth()));

        assertThat(totais).containsExactly(entry(ontem, 20.0), entry(HOJE, 5.5));
    }

    @Test
    void totaisDeOutroPeriodoNaoConsultamOsEstadosDeHoje() {
        fonte.totaisPorDia(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));

        verify(historico, never()).estados(any(), any(), any());
    }

    @Test
    void leituraIgnoraEstadoQueNaoENumero() {
        assertThat(Leitura.de(1.0, "unavailable")).isEmpty();
        assertThat(Leitura.de(1.0, null)).isEmpty();
        assertThat(Leitura.de(1.0, "NaN")).isEmpty();
        assertThat(Leitura.de(1_700_000_000.25, " 12.5 ")).contains(new Leitura(Instant.ofEpochMilli(1_700_000_000_250L), 12.5));
    }
}

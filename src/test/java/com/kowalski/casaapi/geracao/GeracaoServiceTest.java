package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RelogioConfig;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeracaoServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);
    private static final LocalDate HOJE = LocalDate.now(RELOGIO);

    private final FonteGeracaoHomeAssistant fonte = mock(FonteGeracaoHomeAssistant.class);
    private final GeracaoService service = new GeracaoService(fonte, RELOGIO);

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
}

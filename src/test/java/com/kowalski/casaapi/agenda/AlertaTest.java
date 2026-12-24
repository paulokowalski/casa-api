package com.kowalski.casaapi.agenda;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class AlertaTest {

    static final LocalDate DIA = LocalDate.of(2026, 12, 15);

    @Test
    void momentoDeCadaAlerta() {
        LocalTime hora = LocalTime.of(14, 30);
        assertThat(Alerta.NENHUM.momento(DIA, hora)).isEmpty();
        assertThat(Alerta.NA_HORA.momento(DIA, hora)).contains(DIA.atTime(14, 30));
        assertThat(Alerta.UMA_HORA_ANTES.momento(DIA, hora)).contains(DIA.atTime(13, 30));
        assertThat(Alerta.NO_DIA.momento(DIA, hora)).contains(DIA.atTime(8, 0));
        assertThat(Alerta.NA_VESPERA.momento(DIA, hora)).contains(DIA.minusDays(1).atTime(19, 0));
    }

    @Test
    void semHoraAvisaDeManha() {
        assertThat(Alerta.NA_HORA.momento(DIA, null)).contains(DIA.atTime(8, 0));
        assertThat(Alerta.UMA_HORA_ANTES.momento(DIA, null)).contains(DIA.atTime(8, 0));
    }

    @Test
    void noDiaComHoraAntesDasNoveAvisaUmaHoraAntes() {
        assertThat(Alerta.NO_DIA.momento(DIA, LocalTime.of(7, 0))).contains(DIA.atTime(6, 0));
        assertThat(Alerta.NO_DIA.momento(DIA, LocalTime.of(8, 59))).contains(DIA.atTime(7, 59));
        assertThat(Alerta.NO_DIA.momento(DIA, LocalTime.of(9, 0))).contains(DIA.atTime(8, 0));
    }

    @Test
    void umaHoraAntesDaMeiaNoiteCaiNoDiaAnterior() {
        assertThat(Alerta.UMA_HORA_ANTES.momento(DIA, LocalTime.of(0, 30))).contains(DIA.minusDays(1).atTime(23, 30));
    }

    @ParameterizedTest
    @CsvSource({
            "NO_DIA,         2026-12-14T10:00, 18:00, NO_DIA",
            "NO_DIA,         2026-12-15T08:00, 18:00, NO_DIA",
            "NO_DIA,         2026-12-15T08:01, 18:00, UMA_HORA_ANTES",
            "NO_DIA,         2026-12-15T15:00, 18:00, UMA_HORA_ANTES",
            "NA_VESPERA,     2026-12-14T18:59, 10:00, NA_VESPERA",
            "NA_VESPERA,     2026-12-14T20:00, 10:00, NO_DIA",
            "NA_VESPERA,     2026-12-14T20:00,      , NO_DIA",
            "UMA_HORA_ANTES, 2026-12-15T15:00, 15:30, NA_HORA",
            "NA_HORA,        2026-12-15T15:30, 15:30, NA_HORA"
    })
    void valeOPrimeiroAlertaAindaAFrenteDeQuandoFoiMarcado(Alerta escolhido, LocalDateTime marcadoEm, LocalTime hora,
                                                          Alerta vigente) {
        assertThat(escolhido.vigente(marcadoEm, DIA, hora)).contains(vigente);
    }

    @ParameterizedTest
    @CsvSource({
            "NO_DIA,  2026-12-15T08:01,      ",
            "NA_HORA, 2026-12-15T15:31, 15:30",
            "NO_DIA,  2026-12-16T07:00, 18:00",
            "NENHUM,  2026-12-14T10:00, 18:00"
    })
    void semMomentoAFrenteOuSemAlertaNaoHaVigente(Alerta escolhido, LocalDateTime marcadoEm, LocalTime hora) {
        assertThat(escolhido.vigente(marcadoEm, DIA, hora)).isEmpty();
    }
}

package com.kowalski.casaapi.agenda;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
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
}

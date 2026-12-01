package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.Robo;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class PrecosServiceTest {

    private static final Instant AGORA = Instant.parse("2026-11-30T12:00:00Z");

    private static Robo roboHa(int minutos, double intervaloHoras) {
        return new Robo(OffsetDateTime.ofInstant(AGORA.minusSeconds(minutos * 60L), ZoneOffset.UTC), intervaloHoras);
    }

    @Test
    void roboQueAindaNaoRodouEstaDesatualizado() {
        assertThat(PrecosService.desatualizado(null, AGORA)).isTrue();
    }

    @Test
    void roboEmDiaAteDuasRodadasMaisAFolga() {
        assertThat(PrecosService.desatualizado(roboHa(6 * 60 + 29, 3), AGORA)).isFalse();
        assertThat(PrecosService.desatualizado(roboHa(6 * 60 + 31, 3), AGORA)).isTrue();
    }

    @Test
    void intervaloZeradoUsaOPadrao() {
        assertThat(PrecosService.desatualizado(roboHa(60, 0), AGORA)).isFalse();
    }
}

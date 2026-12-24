package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.PassagensRepository.Robo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.kowalski.casaapi.passagens.RotasDeTeste.comIdas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PassagensServiceTest {

    private static final Duration UMA_HORA = Duration.ofHours(1);
    private static final Instant AGORA = Instant.parse("2026-11-21T12:00:00Z");

    @Test
    void recenteNaoEstaDesatualizado() {
        assertFalse(PassagensService.desatualizado(OffsetDateTime.parse("2026-11-21T08:00:00-03:00"), UMA_HORA, AGORA));
    }

    @Test
    void semEnviarHaMaisDeDuasRodadasEstaDesatualizado() {
        assertTrue(PassagensService.desatualizado(OffsetDateTime.parse("2026-11-21T06:00:00-03:00"), UMA_HORA, AGORA));
    }

    @Test
    void semDataEstaDesatualizado() {
        assertTrue(PassagensService.desatualizado(null, UMA_HORA, AGORA));
    }

    private static PassagensResponse listar(OffsetDateTime sincronizado) {
        PassagensRepository repository = mock(PassagensRepository.class);
        OffsetDateTime haUmaSemana = AGORA.atOffset(ZoneOffset.UTC).minusDays(7);
        when(repository.robo()).thenReturn(Optional.of(new Robo(sincronizado, 1, "BRL")));
        when(repository.rotas()).thenReturn(List.of(
                new RotaMonitorada(comIdas(LocalDate.of(2027, 3, 1)), Map.of(), null, haUmaSemana)));
        when(repository.ultimoPreco()).thenReturn(Optional.of(haUmaSemana));
        return new PassagensService(repository, Clock.fixed(AGORA, ZoneOffset.UTC)).listar(30);
    }

    @Test
    void roboParadoNaoAvisaTambemQueNaoAchaPrecos() {
        OffsetDateTime agora = AGORA.atOffset(ZoneOffset.UTC);
        assertThat(listar(agora).semPrecoDesde()).isEqualTo(agora.minusDays(7));
        assertThat(listar(agora.minusDays(1)).semPrecoDesde()).isNull();
        assertThat(listar(agora.minusDays(1)).desatualizado()).isTrue();
    }

    @Test
    void aRespostaDizOsLimitesDoRobo() {
        PassagensResponse resposta = listar(AGORA.atOffset(ZoneOffset.UTC));
        assertThat(resposta.buscasPorRodada()).isEqualTo(30);
        assertThat(resposta.minimoDaMedia()).isEqualTo(10);
    }

    @ParameterizedTest
    @CsvSource({"0, PT6H", "-1, PT6H", "0.5, PT30M", "6, PT6H"})
    void intervaloSemValorPositivoViraSeisHoras(double horas, Duration esperado) {
        assertThat(new Robo(null, horas, "BRL").intervalo()).isEqualTo(esperado);
    }
}

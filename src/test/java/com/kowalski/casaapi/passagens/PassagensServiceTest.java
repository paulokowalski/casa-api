package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.PassagensRepository.Robo;
import com.kowalski.casaapi.passagens.PassagensRepository.SomaDoTrecho;
import com.kowalski.casaapi.passagens.Trecho.Par;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.kowalski.casaapi.passagens.RotasDeTeste.NOME;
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

    private static SomaDoTrecho soma(String destino, LocalDate dia, long total, long buscas) {
        return new SomaDoTrecho(new Trecho(NOME, "AAA", destino, LocalDate.of(2027, 3, 1), null), dia, 1, total, buscas);
    }

    private static Optional<Integer> mediaNaNoiteDeVinteDeNovembro(SomaDoTrecho... somas) {
        Instant noite = Instant.parse("2026-11-21T02:00:00Z");
        PassagensRepository repository = mock(PassagensRepository.class);
        when(repository.robo()).thenReturn(Optional.of(new Robo(null, 1, "BRL")));
        when(repository.rotas()).thenReturn(List.of(
                new RotaMonitorada(comIdas(LocalDate.of(2027, 3, 1)), Map.of(), null, null)));
        when(repository.somas(noite.minus(Duration.ofDays(30)))).thenReturn(List.of(somas));
        return new PassagensService(repository, Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo")))
                .mediaDoPar(new Par(NOME, "AAA", "BBB"), noite);
    }

    @Test
    void mediaDoParContaAteODiaPedidoNoFusoDaCasa() {
        LocalDate dia = LocalDate.of(2026, 11, 20);
        assertThat(mediaNaNoiteDeVinteDeNovembro(soma("BBB", dia, 6_000, 6), soma("BBB", dia.minusDays(1), 8_000, 4),
                soma("BBB", dia.plusDays(1), 90_000, 9), soma("CCC", dia, 90_000, 9))).contains(1_400);
        assertThat(mediaNaNoiteDeVinteDeNovembro(soma("BBB", dia, 9_000, 9), soma("BBB", dia.plusDays(1), 1_000, 1))).isEmpty();
        assertThat(mediaNaNoiteDeVinteDeNovembro()).isEmpty();
    }

    @Test
    void semDadosDoRoboNaoHaMediaDoPar() {
        PassagensRepository vazio = mock(PassagensRepository.class);
        when(vazio.robo()).thenReturn(Optional.empty());
        assertThat(new PassagensService(vazio, Clock.fixed(AGORA, ZoneOffset.UTC)).mediaDoPar(new Par(NOME, "AAA", "BBB"), AGORA))
                .isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"0, PT6H", "-1, PT6H", "0.5, PT30M", "6, PT6H"})
    void intervaloSemValorPositivoViraSeisHoras(double horas, Duration esperado) {
        assertThat(new Robo(null, horas, "BRL").intervalo()).isEqualTo(esperado);
    }
}

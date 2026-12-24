package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.RotaConfigurada.DataDaViagem;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static com.kowalski.casaapi.passagens.RotasDeTeste.HOJE;
import static com.kowalski.casaapi.passagens.RotasDeTeste.NOME;
import static com.kowalski.casaapi.passagens.RotasDeTeste.comIdas;
import static com.kowalski.casaapi.passagens.RotasDeTeste.comPeriodo;
import static com.kowalski.casaapi.passagens.RotasDeTeste.rota;
import static org.assertj.core.api.Assertions.assertThat;

class ViagensDaRotaTest {

    private static final Duration SEIS_HORAS = Duration.ofHours(6);

    private static ViagensDaRota viagens(RotaConfigurada rota) {
        return new ViagensDaRota(rota, HOJE);
    }

    private static Trecho trecho(String origem, String destino, LocalDate ida, LocalDate volta) {
        return new Trecho(NOME, origem, destino, ida, volta);
    }

    @Test
    void venceQuandoNenhumaIdaEDeAmanhaEmDiante() {
        assertThat(viagens(comIdas(HOJE.minusDays(3), HOJE)).vencida()).isTrue();
        assertThat(viagens(comIdas(HOJE.minusDays(3), HOJE.plusDays(1))).vencida()).isFalse();
        assertThat(viagens(comPeriodo(HOJE.minusDays(9), HOJE, 1, null, null)).vencida()).isTrue();
        assertThat(viagens(comPeriodo(HOJE.minusDays(9), HOJE.plusDays(1), 1, null, null)).vencida()).isFalse();
    }

    @Test
    void primeiraIdaEAMenorDeAmanhaEmDiante() {
        assertThat(viagens(comIdas(HOJE.plusDays(9), HOJE, HOJE.plusDays(4))).primeiraIda()).contains(HOJE.plusDays(4));
        assertThat(viagens(comPeriodo(HOJE.minusDays(1), HOJE.plusDays(9), 3, List.of(5, 7), null)).primeiraIda()).contains(HOJE.plusDays(2));
        assertThat(viagens(comIdas(HOJE)).primeiraIda()).isEmpty();
    }

    @Test
    void combinacoesContamSoAsIdasFuturasEmCadaParDeAeroportos() {
        var datas = List.of(new DataDaViagem(HOJE, null), new DataDaViagem(HOJE.plusDays(1), null),
                new DataDaViagem(HOJE.plusDays(2), null), new DataDaViagem(HOJE.plusDays(2), null));
        assertThat(viagens(rota(true, List.of("AAA", "BBB"), List.of("CCC", "DDD", "EEE"), datas, null)).combinacoes()).isEqualTo(12);
    }

    @Test
    void periodoRespeitaOIntervaloAContarDoInicioAsDuracoesEOsDiasDaSemana() {
        LocalDate sexta = LocalDate.of(2027, 1, 1);
        assertThat(viagens(comPeriodo(sexta, sexta.plusDays(6), 3, null, null)).combinacoes()).isEqualTo(3);
        assertThat(viagens(comPeriodo(sexta, sexta.plusDays(6), 1, List.of(5, 7), null)).combinacoes()).isEqualTo(21);
        assertThat(viagens(comPeriodo(sexta, sexta.plusDays(2), 1, null, List.of(4, 6))).combinacoes()).isEqualTo(2);
        assertThat(viagens(comPeriodo(sexta, sexta.plusDays(13), 1, null, List.of())).combinacoes()).isEqualTo(14);
    }

    @Test
    void incluiSoOsAeroportosEAsDatasDaRota() {
        ViagensDaRota datas = viagens(comIdas(HOJE.plusDays(5), HOJE.minusDays(5)));
        assertThat(datas.inclui(trecho("AAA", "BBB", HOJE.plusDays(5), null))).isTrue();
        assertThat(datas.inclui(trecho("AAA", "BBB", HOJE.minusDays(5), null))).isTrue();
        assertThat(datas.inclui(trecho("CCC", "BBB", HOJE.plusDays(5), null))).isFalse();
        assertThat(datas.inclui(trecho("AAA", "CCC", HOJE.plusDays(5), null))).isFalse();
        assertThat(datas.inclui(trecho("AAA", "BBB", HOJE.plusDays(6), null))).isFalse();
        assertThat(datas.inclui(trecho("AAA", "BBB", HOJE.plusDays(5), HOJE.plusDays(9)))).isFalse();

        ViagensDaRota periodo = viagens(comPeriodo(HOJE.plusDays(1), HOJE.plusDays(5), 2, List.of(3, 4), null));
        assertThat(periodo.inclui(trecho("AAA", "BBB", HOJE.plusDays(3), HOJE.plusDays(7)))).isTrue();
        assertThat(periodo.inclui(trecho("AAA", "BBB", HOJE.plusDays(2), HOJE.plusDays(6)))).isFalse();
        assertThat(periodo.inclui(trecho("AAA", "BBB", HOJE.plusDays(3), HOJE.plusDays(8)))).isFalse();
    }

    @Test
    void rotaPequenaValeVinteEQuatroHoras() {
        assertThat(viagens(comIdas(HOJE.plusDays(1))).validadeDoPreco(SEIS_HORAS, 30)).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void rotaGrandeValeDuasVoltasCompletasArredondadasParaCima() {
        RotaConfigurada noventa = comPeriodo(HOJE.plusDays(1), HOJE.plusDays(90), 1, null, null);
        RotaConfigurada noventaEUma = comPeriodo(HOJE.plusDays(1), HOJE.plusDays(91), 1, null, null);
        assertThat(viagens(noventa).validadeDoPreco(SEIS_HORAS, 30)).isEqualTo(Duration.ofHours(36));
        assertThat(viagens(noventaEUma).validadeDoPreco(SEIS_HORAS, 30)).isEqualTo(Duration.ofHours(48));
    }
}

package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuilometragemTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 23);
    static final UUID CARRO = UUID.randomUUID();

    static RegistroDeQuilometragem registro(LocalDate data, int km) {
        return RegistroDeQuilometragem.novo(CARRO, data, km, Instant.EPOCH);
    }

    static Quilometragem de(RegistroDeQuilometragem... registros) {
        return new Quilometragem(List.of(registros));
    }

    @Test
    void semRegistrosNaoTemNada() {
        var vazia = de();
        assertThat(vazia.ultimo()).isEmpty();
        assertThat(vazia.kmPorDia()).isEmpty();
        assertThat(vazia.previsaoDe(50_000)).isEmpty();
        assertThatCode(() -> vazia.exigirQueAvance(0)).doesNotThrowAnyException();
    }

    @Test
    void aMediaPrecisaDe30DiasEntreOsRegistros() {
        assertThat(de(registro(HOJE.minusDays(29), 44_000), registro(HOJE, 45_000)).kmPorDia()).isEmpty();
        assertThat(de(registro(HOJE.minusDays(30), 44_100), registro(HOJE, 45_000)).kmPorDia()).contains(30.0);
    }

    @Test
    void registroSemDataNaoEntraNaMedia() {
        assertThat(de(registro(null, 10_000), registro(HOJE, 45_000)).kmPorDia()).isEmpty();
        assertThat(de(registro(null, 10_000)).kmPorDia()).isEmpty();
        assertThat(de(registro(null, 10_000), registro(HOJE.minusDays(100), 44_000), registro(HOJE, 45_000)).kmPorDia())
                .contains(10.0);
    }

    @Test
    void aMediaUsaOMaisAntigoDoUltimoAno() {
        var registros = de(registro(HOJE.minusDays(800), 0), registro(HOJE.minusDays(200), 41_000),
                registro(HOJE.minusDays(60), 44_800), registro(HOJE, 45_000));
        assertThat(registros.kmPorDia()).contains(20.0);
    }

    @Test
    void registroDeExatamenteUmAnoAindaEntraNaMedia() {
        var registros = de(registro(HOJE.minusDays(365), 37_700), registro(HOJE.minusDays(60), 44_800),
                registro(HOJE, 45_000));
        assertThat(registros.kmPorDia()).contains(20.0);
    }

    @Test
    void semRegistroNoUltimoAnoAMediaUsaOMaisRecenteAntesDele() {
        var registros = de(registro(HOJE.minusDays(900), 0), registro(HOJE.minusDays(400), 41_000), registro(HOJE, 45_000));
        assertThat(registros.kmPorDia()).contains(10.0);
    }

    @Test
    void previsaoContaDoUltimoRegistroEArredondaParaCima() {
        var registros = de(registro(HOJE.minusDays(130), 44_100), registro(HOJE.minusDays(100), 45_000));
        assertThat(registros.previsaoDe(46_000)).contains(HOJE.minusDays(100).plusDays(34));
    }

    @Test
    void carroParadoNaoTemPrevisao() {
        assertThat(de(registro(HOJE.minusDays(60), 45_000), registro(HOJE, 45_000)).previsaoDe(50_000)).isEmpty();
    }

    @Test
    void registroMenorQueOUltimoERecusadoComOValor() {
        var registros = de(registro(HOJE.minusDays(60), 45_000));
        assertThatThrownBy(() -> registros.exigirQueAvance(44_999)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A quilometragem não pode ser menor que a última registrada (45.000 km)");
        assertThatCode(() -> registros.exigirQueAvance(45_000)).doesNotThrowAnyException();
    }
}

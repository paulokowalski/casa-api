package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.PrevisaoDosDiscos.Medicao;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PrevisaoDosDiscosTest {

    static final LocalDate HOJE = LocalDate.of(2027, 1, 3);

    private static List<Medicao> ate(LocalDate ultimoDia, String nome, long total, long... usados) {
        List<Medicao> lista = new ArrayList<>();
        for (int i = 0; i < usados.length; i++) {
            lista.add(new Medicao(nome, ultimoDia.minusDays(usados.length - 1L - i), total, usados[i], 100.0 * usados[i] / total));
        }
        return lista;
    }

    private static List<ServidorPrevisaoDiscoResponse> prever(long... usados) {
        return PrevisaoDosDiscos.calcular(ate(HOJE, "Mídia", 1000, usados), HOJE);
    }

    @Test
    void discoQueCresceTodoDiaDizQuantosDiasFaltam() {
        assertThat(prever(100, 110, 120, 130, 140, 150, 165))
                .containsExactly(new ServidorPrevisaoDiscoResponse("Mídia", 10, 83));
    }

    @Test
    void discoParadoOuEsvaziandoNaoAparece() {
        assertThat(prever(500, 500, 500, 500, 500, 500, 500)).isEmpty();
        assertThat(prever(700, 690, 680, 670, 660, 650, 640)).isEmpty();
    }

    @Test
    void copiaGrandeNumDiaSoNaoViraPrevisao() {
        assertThat(prever(100, 100, 100, 100, 100, 100, 600)).isEmpty();
    }

    @Test
    void menosDeSeteDiasMedidosNaoDaPrevisao() {
        assertThat(prever(100, 110, 120, 130, 140, 150)).isEmpty();
    }

    @Test
    void diaSemMedicaoContaNoTempoPassado() {
        List<Medicao> comBuraco = Stream.of(12, 10, 8, 6, 4, 2, 0)
                .map(atras -> new Medicao("Mídia", HOJE.minusDays(atras), 1000, 220 - atras * 10L, 22 - atras)).toList();

        assertThat(PrevisaoDosDiscos.calcular(comBuraco, HOJE))
                .containsExactly(new ServidorPrevisaoDiscoResponse("Mídia", 10, 78));
    }

    @Test
    void discoSemMedicaoDesdeAnteontemNaoDaPrevisao() {
        long[] crescendo = {100, 110, 120, 130, 140, 150, 160};

        assertThat(PrevisaoDosDiscos.calcular(ate(HOJE.minusDays(1), "Mídia", 1000, crescendo), HOJE)).hasSize(1);
        assertThat(PrevisaoDosDiscos.calcular(ate(HOJE.minusDays(2), "Mídia", 1000, crescendo), HOJE)).isEmpty();
    }

    @Test
    void discoTrocadoSoUsaAsMedicoesDoTamanhoNovo() {
        List<Medicao> trocado = new ArrayList<>(ate(HOJE.minusDays(6), "Mídia", 500, 10, 20, 30, 40, 50, 60, 70));
        trocado.addAll(ate(HOJE, "Mídia", 2000, 100, 110, 120, 130, 140, 150));
        assertThat(PrevisaoDosDiscos.calcular(trocado, HOJE)).isEmpty();

        List<Medicao> comSeteDias = new ArrayList<>(ate(HOJE.minusDays(7), "Mídia", 500, 400, 400, 400, 400, 400, 400, 400));
        comSeteDias.addAll(ate(HOJE, "Mídia", 2000, 100, 110, 120, 130, 140, 150, 160));
        assertThat(PrevisaoDosDiscos.calcular(comSeteDias, HOJE))
                .containsExactly(new ServidorPrevisaoDiscoResponse("Mídia", 10, 184));
    }

    @Test
    void espacoReservadoDoSistemaDeArquivosNaoContaComoLivre() {
        List<Medicao> comReserva = Stream.of(6, 5, 4, 3, 2, 1, 0)
                .map(atras -> new Medicao("Mídia", HOJE.minusDays(atras), 1000, 475 - atras * 5L, (475 - atras * 5) / 9.5)).toList();

        assertThat(PrevisaoDosDiscos.calcular(comReserva, HOJE))
                .containsExactly(new ServidorPrevisaoDiscoResponse("Mídia", 5, 95));
    }

    @Test
    void discoCheioDaZeroDias() {
        assertThat(prever(940, 950, 960, 970, 980, 990, 1000))
                .containsExactly(new ServidorPrevisaoDiscoResponse("Mídia", 10, 0));
    }

    @Test
    void discoQueAcabouDeGanharOPrimeiroArquivoUsaOTamanhoTotal() {
        List<Medicao> semPercentual = Stream.of(6, 5, 4, 3, 2, 1, 0)
                .map(atras -> new Medicao("Mídia", HOJE.minusDays(atras), 1000, 60 - atras * 10L, 0)).toList();

        assertThat(PrevisaoDosDiscos.calcular(semPercentual, HOJE))
                .containsExactly(new ServidorPrevisaoDiscoResponse("Mídia", 10, 94));
    }

    @Test
    void cadaDiscoTemASuaPrevisao() {
        List<Medicao> doisDiscos = new ArrayList<>(ate(HOJE, "HD 320", 1000, 100, 120, 140, 160, 180, 200, 220));
        doisDiscos.addAll(ate(HOJE, "Mídia", 1000, 500, 501, 502, 503, 504, 505, 506));

        assertThat(PrevisaoDosDiscos.calcular(doisDiscos, HOJE)).containsExactly(
                new ServidorPrevisaoDiscoResponse("HD 320", 20, 39), new ServidorPrevisaoDiscoResponse("Mídia", 1, 494));
    }

    @Test
    void crescimentoDeMenosDeUmBytePorDiaNaoAparece() {
        assertThat(prever(100, 100, 100, 100, 101, 101, 101)).isEmpty();
        assertThat(PrevisaoDosDiscos.calcular(List.of(), HOJE)).isEmpty();
    }
}

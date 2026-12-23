package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ComSol;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ConsumoDaHora;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConsumoComSolTest {

    private static final LocalDateTime MEIO_DIA = LocalDateTime.of(2026, 12, 20, 12, 0);
    private static final LocalDateTime NOITE = LocalDateTime.of(2026, 12, 20, 22, 0);
    private static final String QUARTO = "climate.quarto";
    private static final String SALA = "climate.sala";

    @Test
    void consumoMenorQueAGeracaoCabeInteiro() {
        assertThat(ConsumoComSol.calcular(List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 1.5)), Map.of(MEIO_DIA, 2000.0)))
                .containsExactly(new ComSol(QUARTO, 1.5, 1.5));
    }

    @Test
    void consumoMaiorQueAGeracaoSoContaOQueFoiGerado() {
        assertThat(ConsumoComSol.calcular(List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 1.5)), Map.of(MEIO_DIA, 600.0)))
                .containsExactly(new ComSol(QUARTO, 1.5, 0.6));
    }

    @Test
    void variosAresDividemAGeracaoPeloConsumoDeCadaUm() {
        List<ConsumoDaHora> consumos = List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 3.0), new ConsumoDaHora(SALA, MEIO_DIA, 1.0));

        assertThat(ConsumoComSol.calcular(consumos, Map.of(MEIO_DIA, 2000.0)))
                .containsExactly(new ComSol(QUARTO, 3.0, 1.5), new ComSol(SALA, 1.0, 0.5));
    }

    @Test
    void somaAsHorasEDeNoiteNadaCabeNoSol() {
        List<ConsumoDaHora> consumos = List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 1.0), new ConsumoDaHora(QUARTO, NOITE, 2.0));

        assertThat(ConsumoComSol.calcular(consumos, Map.of(MEIO_DIA, 2000.0, NOITE, 0.0)))
                .containsExactly(new ComSol(QUARTO, 3.0, 1.0));
    }

    @Test
    void horaSemGeracaoRegistradaFicaForaDosDoisTotais() {
        List<ConsumoDaHora> consumos = List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 1.0), new ConsumoDaHora(QUARTO, NOITE, 2.0));

        assertThat(ConsumoComSol.calcular(consumos, Map.of(MEIO_DIA, 2000.0)))
                .containsExactly(new ComSol(QUARTO, 1.0, 1.0));
        assertThat(ConsumoComSol.calcular(consumos, Map.of())).isEmpty();
    }

    @Test
    void consumoZeroEGeracaoNegativaNaoQuebramAConta() {
        assertThat(ConsumoComSol.calcular(List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 0.0)), Map.of(MEIO_DIA, 500.0)))
                .containsExactly(new ComSol(QUARTO, 0.0, 0.0));
        assertThat(ConsumoComSol.calcular(List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 1.0)), Map.of(MEIO_DIA, -5.0)))
                .containsExactly(new ComSol(QUARTO, 1.0, 0.0));
    }

    @Test
    void arredondaSoNoTotal() {
        List<ConsumoDaHora> consumos = List.of(new ConsumoDaHora(QUARTO, MEIO_DIA, 0.004), new ConsumoDaHora(QUARTO, NOITE, 0.004));

        assertThat(ConsumoComSol.calcular(consumos, Map.of(MEIO_DIA, 2000.0, NOITE, 2000.0)))
                .containsExactly(new ComSol(QUARTO, 0.01, 0.01));
    }
}

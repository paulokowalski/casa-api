package com.kowalski.casaapi.crescimento.exame;

import com.kowalski.casaapi.crescimento.exame.ExameDtos.ExameInput;
import org.junit.jupiter.api.Test;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class ExameInputTest {

    @Test
    void exameComNomeEDataPassa() {
        assertThat(mensagens(new ExameInput("Hemograma", HOJE, null))).isEmpty();
    }

    @Test
    void semNomeERecusado() {
        assertThat(mensagens(new ExameInput(null, HOJE, null))).containsExactly("Dê um nome ao exame (ex.: Hemograma)");
        assertThat(mensagens(new ExameInput("   ", HOJE, null))).containsExactly("Dê um nome ao exame (ex.: Hemograma)");
    }

    @Test
    void nomeVaiAte120CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new ExameInput("  " + "n".repeat(120) + "  ", HOJE, null))).isEmpty();
        assertThat(new ExameInput(" Hemograma ", HOJE, null).titulo()).isEqualTo("Hemograma");
        assertThat(mensagens(new ExameInput("n".repeat(121), HOJE, null)))
                .containsExactly("O nome do exame pode ter até 120 caracteres");
    }

    @Test
    void dataEObrigatoriaENaoPodeSerNoFuturo() {
        assertThat(mensagens(new ExameInput("Hemograma", null, null))).containsExactly("Informe a data do exame");
        assertThat(mensagens(new ExameInput("Hemograma", HOJE.plusDays(1), null)))
                .containsExactly("A data do exame não pode ser no futuro");
    }

    @Test
    void observacaoVaiAte1000CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new ExameInput("Hemograma", HOJE, "  " + "o".repeat(1000) + "  "))).isEmpty();
        assertThat(new ExameInput("Hemograma", HOJE, " Em jejum ").observacao()).isEqualTo("Em jejum");
        assertThat(mensagens(new ExameInput("Hemograma", HOJE, "o".repeat(1001))))
                .containsExactly("A observação pode ter até 1000 caracteres");
    }
}

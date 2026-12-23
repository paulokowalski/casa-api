package com.kowalski.casaapi.crescimento.consulta;

import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.ConsultaInput;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.PerguntaInput;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class ConsultaInputTest {

    @Test
    void consultaDeHojeSoComADataPassa() {
        assertThat(mensagens(new ConsultaInput(HOJE, null, null))).isEmpty();
        assertThat(mensagens(new ConsultaInput(HOJE.plusDays(10), LocalTime.of(14, 30), "Dra. Teste"))).isEmpty();
    }

    @Test
    void dataEObrigatoriaENaoPodeSerNoPassado() {
        assertThat(mensagens(new ConsultaInput(null, null, null))).containsExactly("Informe a data");
        assertThat(mensagens(new ConsultaInput(HOJE.minusDays(1), null, null)))
                .containsExactly("A consulta não pode ser marcada para uma data que já passou");
    }

    @Test
    void profissionalVaiAte80CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new ConsultaInput(HOJE, null, " " + "p".repeat(80) + " "))).isEmpty();
        assertThat(mensagens(new ConsultaInput(HOJE, null, "p".repeat(81))))
                .containsExactly("O profissional ou local pode ter até 80 caracteres");
    }

    @Test
    void profissionalEmBrancoViraNulo() {
        assertThat(new ConsultaInput(HOJE, null, "  ").profissional()).isNull();
        assertThat(new ConsultaInput(HOJE, null, " Dra. Teste ").profissional()).isEqualTo("Dra. Teste");
    }

    @Test
    void perguntaPrecisaDeTextoDeAte300Caracteres() {
        assertThat(mensagens(new PerguntaInput(" " + "t".repeat(300) + " ", false))).isEmpty();
        assertThat(mensagens(new PerguntaInput("  ", false))).containsExactly("Escreva a pergunta");
        assertThat(mensagens(new PerguntaInput(null, false))).containsExactly("Escreva a pergunta");
        assertThat(mensagens(new PerguntaInput("t".repeat(301), false)))
                .containsExactly("A pergunta pode ter até 300 caracteres");
        assertThat(new PerguntaInput(" Pode viajar? ", false).texto()).isEqualTo("Pode viajar?");
    }
}

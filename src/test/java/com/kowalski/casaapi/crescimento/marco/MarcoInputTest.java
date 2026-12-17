package com.kowalski.casaapi.crescimento.marco;

import com.kowalski.casaapi.crescimento.marco.MarcoDtos.MarcoInput;
import org.junit.jupiter.api.Test;

import static com.kowalski.casaapi.crescimento.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.crescimento.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class MarcoInputTest {

    @Test
    void marcoSemNadaOuDeHojePassa() {
        assertThat(mensagens(new MarcoInput(null, null))).isEmpty();
        assertThat(mensagens(new MarcoInput(HOJE, "Sorriu para o papai"))).isEmpty();
    }

    @Test
    void marcoNoFuturoERecusado() {
        assertThat(mensagens(new MarcoInput(HOJE.plusDays(1), null))).containsExactly("A data não pode ser no futuro");
    }

    @Test
    void anotacaoVaiAte500CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new MarcoInput(HOJE, "  " + "n".repeat(500) + "  "))).isEmpty();
        assertThat(new MarcoInput(HOJE, "  Sorriu ").nota()).isEqualTo("Sorriu");
        assertThat(mensagens(new MarcoInput(HOJE, "n".repeat(501)))).containsExactly("A anotação pode ter até 500 caracteres");
    }
}

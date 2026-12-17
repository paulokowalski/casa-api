package com.kowalski.casaapi.crescimento.familia;

import com.kowalski.casaapi.crescimento.familia.FamiliaDtos.NovaFamilia;
import com.kowalski.casaapi.crescimento.familia.FamiliaDtos.NovoMembro;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static com.kowalski.casaapi.crescimento.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class FamiliaDtosTest {

    @Test
    void nomeDaFamiliaEObrigatorio() {
        for (String nome : Arrays.asList(null, "", "   ")) {
            assertThat(mensagens(new NovaFamilia(nome))).as(String.valueOf(nome)).containsExactly("Informe o nome da família");
        }
    }

    @Test
    void nomeDaFamiliaVaiAte80CaracteresSemContarOsEspacosEmVolta() {
        assertThat(mensagens(new NovaFamilia("  " + "F".repeat(80) + "  "))).isEmpty();
        assertThat(new NovaFamilia("  Família Silva ").nome()).isEqualTo("Família Silva");
        assertThat(mensagens(new NovaFamilia("F".repeat(81)))).containsExactly("O nome da família pode ter até 80 caracteres");
    }

    @Test
    void membroPrecisaDoUsuarioEDoPapel() {
        assertThat(mensagens(new NovoMembro(2L, PapelFamilia.LEITOR))).isEmpty();
        assertThat(mensagens(new NovoMembro(null, PapelFamilia.LEITOR))).containsExactly("Informe o usuário e o papel");
        assertThat(mensagens(new NovoMembro(2L, null))).containsExactly("Informe o usuário e o papel");
    }
}

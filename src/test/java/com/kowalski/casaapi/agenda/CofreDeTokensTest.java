package com.kowalski.casaapi.agenda;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CofreDeTokensTest {

    static CofreDeTokens cofre(byte preenchimento) {
        byte[] chave = new byte[32];
        java.util.Arrays.fill(chave, preenchimento);
        return new CofreDeTokens(new GoogleProperties("id", "segredo", Base64.getEncoder().encodeToString(chave), null));
    }

    @Test
    void cifraEDecifraSemGuardarOTextoAberto() {
        CofreDeTokens c = cofre((byte) 1);

        String guardado = c.cifrar("1//token-de-teste");

        assertThat(guardado).doesNotContain("token-de-teste");
        assertThat(c.cifrar("1//token-de-teste")).isNotEqualTo(guardado);
        assertThat(c.decifrar(guardado)).isEqualTo("1//token-de-teste");
    }

    @Test
    void outraChaveNaoAbre() {
        String guardado = cofre((byte) 1).cifrar("segredo");

        assertThatThrownBy(() -> cofre((byte) 2).decifrar(guardado)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void chaveDeTamanhoErradoERecusada() {
        var c = new CofreDeTokens(new GoogleProperties("id", "s", Base64.getEncoder().encodeToString(new byte[16]), null));

        assertThatThrownBy(() -> c.cifrar("x")).isInstanceOf(IllegalStateException.class).hasMessageContaining("32 bytes");
    }
}

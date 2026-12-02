package com.kowalski.casaapi.errotela;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ErroDaTelaInputTest {

    @Test
    void camposDeUmaLinhaNaoQuebramOLog() {
        var erro = new ErroDaTelaInput("TypeError: x\n2026-01-01 ERRO-TELA falso", null, null, "/tela\r\nx", "1.0", "Safari\n");

        assertThat(erro.mensagem()).isEqualTo("TypeError: x 2026-01-01 ERRO-TELA falso");
        assertThat(erro.tela()).isEqualTo("/tela x");
        assertThat(erro.navegador()).isEqualTo("Safari");
    }

    @Test
    void textosLongosSaoCortados() {
        var erro = new ErroDaTelaInput("m".repeat(1000), "p".repeat(10_000), null, null, null, null);

        assertThat(erro.mensagem()).hasSize(ErroDaTelaInput.LIMITE_LINHA + 1).endsWith("…");
        assertThat(erro.pilha()).hasSize(ErroDaTelaInput.LIMITE_TEXTO + 1).endsWith("…");
    }

    @Test
    void camposAusentesViramTextoVazio() {
        var erro = new ErroDaTelaInput(null, null, null, null, null, null);

        assertThat(erro.mensagem()).isEmpty();
        assertThat(erro.pilha()).isEmpty();
        assertThat(erro.componentes()).isEmpty();
    }
}

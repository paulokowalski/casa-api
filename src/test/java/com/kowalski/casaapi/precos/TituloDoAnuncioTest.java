package com.kowalski.casaapi.precos;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class TituloDoAnuncioTest {

    private static final BigDecimal PRECO = new BigDecimal("3752.96");

    @Test
    void precoLiquidoSeparaOCheioOPercentualEOValorDeVolta() {
        var lido = TituloDoAnuncio.ler("Console E2E 1TB · R$ 3.950,48 com 5% de cashback (R$ 197,52 de volta)", PRECO);

        assertThat(lido.texto()).isEqualTo("Console E2E 1TB");
        assertThat(lido.cashback().precoCheio()).isEqualByComparingTo("3950.48");
        assertThat(lido.cashback().percentual()).isEqualByComparingTo("5");
        assertThat(lido.cashback().valor()).isEqualByComparingTo("197.52");
    }

    @Test
    void semDescontoNoPrecoOCheioEhOProprioPreco() {
        var lido = TituloDoAnuncio.ler("Console E2E · 2.5% de cashback (R$ 1.093,82 de volta)", PRECO);

        assertThat(lido.texto()).isEqualTo("Console E2E");
        assertThat(lido.cashback().precoCheio()).isEqualByComparingTo(PRECO);
        assertThat(lido.cashback().percentual()).isEqualByComparingTo("2.5");
        assertThat(lido.cashback().valor()).isEqualByComparingTo("1093.82");
    }

    @Test
    void valoresNaCasaDosMilhoesSaoLidos() {
        assertThat(TituloDoAnuncio.ler("X · R$ 1.234.567,89 com 10% de cashback (R$ 123.456,79 de volta)", PRECO)
                .cashback().precoCheio()).isEqualByComparingTo("1234567.89");
    }

    @Test
    void separadorNoMeioDoTituloContinuaNoTitulo() {
        assertThat(TituloDoAnuncio.ler("Console · Azul · 5% de cashback (R$ 10,00 de volta)", PRECO).texto())
                .isEqualTo("Console · Azul");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"Console E2E 1TB", "Console · Azul", "Capa com 5% de cashback",
            "Console E2E · R$ 3.950,48 com 5% de cashback (R$ 197,5", "Console · 5% de cashback (R$ 10,00 de volta) novo"})
    void tituloSemCashbackLegivelFicaComoVeio(String gravado) {
        assertThat(TituloDoAnuncio.ler(gravado, PRECO)).isEqualTo(new TituloDoAnuncio(gravado, null));
    }
}

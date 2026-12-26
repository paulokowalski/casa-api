package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompraDeProdutoInputTest {

    private static CompraDeProdutoInput compra(String valor, String loja) {
        return new CompraDeProdutoInput(valor == null ? null : new BigDecimal(valor), loja, HOJE);
    }

    private static CompraDeProdutoInput compradaEm(LocalDate dia) {
        return new CompraDeProdutoInput(BigDecimal.TEN, null, dia);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.01", "1234.50", "1000000", "1000000.00"})
    void valorDentroDaFaixaPassa(String valor) {
        assertThat(mensagens(compra(valor, null))).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "0.00", "-1", "10.005", "1000000.01"})
    void valorForaDaFaixaDizOMotivo(String valor) {
        assertThat(mensagens(compra(valor, null))).isNotEmpty()
                .containsOnly("O valor pago deve ficar entre 0,01 e 1.000.000, com até 2 casas");
    }

    @Test
    void lojaEOpcionalSemEspacosEVaiAte120Letras() {
        assertThat(compra("10", "   ").loja()).isNull();
        assertThat(compra("10", "  Loja Teste ").loja()).isEqualTo("Loja Teste");
        assertThat(mensagens(compra("10", "l".repeat(120)))).isEmpty();
        assertThat(mensagens(compra("10", "l".repeat(121)))).containsExactly("A loja pode ter até 120 caracteres");
    }

    @Test
    void semDataDizOQueFalta() {
        assertThat(mensagens(compradaEm(null))).containsExactly("Informe a data da compra");
    }

    @Test
    void dataVaiDeUmAnoAtrasAteHoje() {
        assertThatCode(() -> compradaEm(HOJE).conferir(HOJE)).doesNotThrowAnyException();
        assertThatCode(() -> compradaEm(HOJE.minusYears(1)).conferir(HOJE)).doesNotThrowAnyException();
        assertThatThrownBy(() -> compradaEm(HOJE.plusDays(1)).conferir(HOJE))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A data da compra não pode ser futura");
        assertThatThrownBy(() -> compradaEm(HOJE.minusYears(1).minusDays(1)).conferir(HOJE))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Confira o ano da compra");
    }

    @Test
    void vigiaVaiAteSeteDiasDepoisDaCompraPassandoOAno() {
        assertThat(compradaEm(LocalDate.of(2026, 12, 28)).fimDaVigia()).isEqualTo(LocalDate.of(2027, 1, 4));
    }

    @Test
    void vigiarSemValorQuerDizerNao() {
        assertThat(new NovaCompraDeProdutoInput(7L, null, compradaEm(HOJE)).vigiar()).isFalse();
        assertThat(new NovaCompraDeProdutoInput(7L, true, compradaEm(HOJE)).vigiar()).isTrue();
    }

    @Test
    void novaCompraPedeOProdutoEValidaACompra() {
        assertThat(mensagens(new NovaCompraDeProdutoInput(null, false, compradaEm(HOJE)))).containsExactly("Informe o produto");
        assertThat(mensagens(new NovaCompraDeProdutoInput(7L, false, null))).containsExactly("Informe a compra");
        assertThat(mensagens(new NovaCompraDeProdutoInput(7L, false, compradaEm(null))))
                .containsExactly("Informe a data da compra");
    }
}

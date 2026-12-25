package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompraInputTest {

    private static CompraInput compra(String origem, String destino, String companhia, String valor) {
        return new CompraInput(origem, destino, HOJE, null, companhia, valor == null ? null : new BigDecimal(valor));
    }

    private static CompraInput comDatas(LocalDate ida, LocalDate volta) {
        return new CompraInput("FOR", "GRU", ida, volta, null, BigDecimal.TEN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.01", "1234.50", "1000000", "1000000.00"})
    void valorDentroDaFaixaPassa(String valor) {
        assertThat(mensagens(compra("FOR", "GRU", null, valor))).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "0.00", "-1", "10.005", "1000000.01"})
    void valorForaDaFaixaDizOMotivo(String valor) {
        assertThat(mensagens(compra("FOR", "GRU", null, valor))).isNotEmpty()
                .containsOnly("O valor pago deve ficar entre 0,01 e 1.000.000, com até 2 casas");
    }

    @Test
    void aeroportosFicamEmMaiusculasESemEspacos() {
        CompraInput compra = compra(" for", "gru ", "  Cia Teste ", "10");
        assertThat(mensagens(compra)).isEmpty();
        assertThat(compra).extracting(CompraInput::origem, CompraInput::destino, CompraInput::companhia)
                .containsExactly("FOR", "GRU", "Cia Teste");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "FO", "FORT", "F0R"})
    void aeroportoPrecisaDeTresLetras(String codigo) {
        assertThat(mensagens(compra(codigo, "GRU", null, "10"))).containsExactly("Informe a origem com 3 letras (ex.: FOR)");
        assertThat(mensagens(compra("FOR", codigo, null, "10"))).containsExactly("Informe o destino com 3 letras (ex.: GRU)");
    }

    @Test
    void companhiaEOpcionalEVaiAte200Letras() {
        assertThat(compra("FOR", "GRU", "   ", "10").companhia()).isNull();
        assertThat(mensagens(compra("FOR", "GRU", "c".repeat(200), "10"))).isEmpty();
        assertThat(mensagens(compra("FOR", "GRU", "c".repeat(201), "10")))
                .containsExactly("A companhia pode ter até 200 caracteres");
    }

    @Test
    void semIdaDizOQueFalta() {
        assertThat(mensagens(comDatas(null, HOJE))).containsExactly("Informe a data de ida");
    }

    @Test
    void origemEDestinoIguaisSaoRecusados() {
        assertThatThrownBy(() -> compra("FOR", "for", null, "10").conferir(HOJE))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Origem e destino não podem ser o mesmo aeroporto");
    }

    @ParameterizedTest
    @CsvSource({"2025-12-17, ", "2026-12-16, 2026-12-16", "2027-01-01, 2028-01-01", "2031-12-17, 2032-12-16"})
    void datasNoLimitePassam(LocalDate ida, LocalDate volta) {
        assertThatCode(() -> comDatas(ida, volta).conferir(HOJE)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({
            "2025-12-16, , Confira o ano da ida",
            "2031-12-18, , Confira o ano da ida",
            "2027-01-02, 2027-01-01, A volta não pode ser antes da ida",
            "2027-01-01, 2028-01-02, Confira o ano da volta"})
    void datasForaDoLimiteDizemOMotivo(LocalDate ida, LocalDate volta, String motivo) {
        assertThatThrownBy(() -> comDatas(ida, volta).conferir(HOJE))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(motivo);
    }
}

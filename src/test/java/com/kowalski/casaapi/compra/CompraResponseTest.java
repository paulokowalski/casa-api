package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.support.Login;
import com.kowalski.casaapi.categoria.Categorias;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CompraResponseTest {

    private static CompraParcela parcela(String produto, String cartao, int numero, int total, String valor, Categorias cat) {
        Compra compra = Compra.builder().id(UUID.randomUUID()).nomeProduto(produto).tipoLancamento(TipoLancamento.builder().id(UUID.randomUUID()).nome(cartao).build())
                .numeroParcelas(total).pessoa(Login.pessoa(Login.ANA_ID, "ana")).valorProduto(new BigDecimal(valor).multiply(BigDecimal.valueOf(total)))
                .dataCompra(LocalDate.of(2026, 1, 10)).categoria(cat).build();
        return CompraParcela.builder().compra(compra).numeroParcela(numero).valorParcela(new BigDecimal(valor))
                .dataParcela(LocalDate.of(2026, 2, 10)).build();
    }

    private final Categorias mercado = Categorias.builder().nome("Mercado").build();

    @Test
    void montaCadaParcelaComOsCamposDaTela() {
        CompraParcela p = parcela("tv", "nubank", 2, 5, "100.00", mercado);

        CompraParcelaResponse r = CompraResponse.de(List.of(p), "TODOS").compras().get(0);

        assertThat(r.id()).isEqualTo(p.getCompra().getId().toString());
        assertThat(r.nomeCompra()).isEqualTo("TV");
        assertThat(r.nomeCartao()).isEqualTo("NUBANK");
        assertThat(r.nomePessoa()).isEqualTo("ANA");
        assertThat(r.categoria()).isEqualTo("MERCADO");
        assertThat(r.valorParcela()).isEqualByComparingTo("100");
        assertThat(r.valorTotal()).isEqualByComparingTo("500");
        assertThat(r.numeroParcela()).isEqualTo(2);
        assertThat(r.numeroTotalParcela()).isEqualTo(5);
        assertThat(r.ultimaParcela()).isEqualTo("NÃO");
        assertThat(r.valorFaltante()).isEqualByComparingTo("300");
    }

    @Test
    void ultimaParcelaNaoTemValorFaltanteECategoriaVaziaViraTextoVazio() {
        CompraParcelaResponse r = CompraResponse.de(
                List.of(parcela("tv", "nubank", 3, 3, "10.00", null)), "TODOS").compras().get(0);

        assertThat(r.ultimaParcela()).isEqualTo("SIM");
        assertThat(r.valorFaltante()).isEqualByComparingTo("0");
        assertThat(r.categoria()).isEmpty();
    }

    @Test
    void filtroDeUltimaParcelaIgnoraAcentos() {
        List<CompraParcela> parcelas = List.of(
                parcela("a", "nubank", 1, 1, "10.00", null),
                parcela("b", "nubank", 1, 2, "20.00", null));

        assertThat(CompraResponse.de(parcelas, "SIM").compras())
                .extracting(CompraParcelaResponse::nomeCompra).containsExactly("A");
        assertThat(CompraResponse.de(parcelas, "NAO").compras())
                .extracting(CompraParcelaResponse::nomeCompra).containsExactly("B");
        assertThat(CompraResponse.de(parcelas, "TODOS").compras()).hasSize(2);
        assertThat(CompraResponse.de(parcelas, null).compras()).hasSize(2);
    }

    @Test
    void cadaParcelaTrazAPrimeiraFaturaDaCompra() {
        CompraParcela semFaturaGuardada = parcela("tv", "nubank", 1, 1, "10.00", null);
        Compra guardada = Compra.builder().id(UUID.randomUUID()).nomeProduto("tv").tipoLancamento(TipoLancamento.builder().nome("nubank").build())
                .numeroParcelas(1).pessoa(Login.pessoa(Login.ANA_ID, "ana")).valorProduto(BigDecimal.TEN)
                .dataCompra(LocalDate.of(2026, 1, 28)).primeiraFatura(LocalDate.of(2026, 3, 1)).build();
        CompraParcela comFaturaGuardada = CompraParcela.builder().compra(guardada).numeroParcela(1).valorParcela(BigDecimal.TEN)
                .dataParcela(LocalDate.of(2026, 3, 28)).build();

        assertThat(CompraResponse.de(List.of(semFaturaGuardada, comFaturaGuardada)).compras())
                .extracting(CompraParcelaResponse::primeiraFatura).containsExactly(YearMonth.of(2026, 2), YearMonth.of(2026, 3));
    }

    @Test
    void registroSemFaturaGuardadaTrazOMesSeguinteAoDaCompra() {
        LocalDate compra = LocalDate.of(2026, 12, 27);
        LocalDate semFatura = null;

        assertThat(new CompraRegistroResponse(null, "TV", BigDecimal.TEN, compra, semFatura, 1, "ANA", "NUBANK", null, null).primeiraFatura())
                .isEqualTo(YearMonth.of(2027, 1));
        assertThat(new CompraRegistroResponse(null, "TV", BigDecimal.TEN, compra, LocalDate.of(2027, 2, 1), 1, "ANA", "NUBANK", null, null).primeiraFatura())
                .isEqualTo(YearMonth.of(2027, 2));
    }
}

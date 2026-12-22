package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.categoria.Categorias;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.support.Login;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatNoException;

class CompraInputTest {

    private static final LocalDate DATA = LocalDate.of(2026, 1, 15);
    private static final UUID TIPO = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID CATEGORIA = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static CompraInput input(String pessoas, String valor, Integer parcelas) {
        return new CompraInput("geladeira", new BigDecimal(valor), DATA, parcelas, pessoas, TIPO, CATEGORIA, null);
    }

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<String> mensagens(CompraInput input) {
        return VALIDADOR.validate(input).stream().map(ConstraintViolation::getMessage).toList();
    }

    private static void validarEDividir(CompraInput input) {
        input.validar();
        input.dividirEntrePessoas();
    }

    @Test
    void compraValidaPassaNaValidacao() {
        assertThat(mensagens(input("Ana", "100.00", 1))).isEmpty();
        assertThatNoException().isThrownBy(() -> input("Ana", "100.00", 1).validar());
    }

    @Test
    void pessoaEmBrancoERecusadaNaValidacao() {
        assertThat(mensagens(input("  ", "100.00", 1))).containsExactly("O nome da pessoa é obrigatório");
    }

    @Test
    void listaDePessoasSoComVirgulasERecusadaPelaRegraDaCompra() {
        assertThat(mensagens(input(" , ", "100.00", 1))).isEmpty();
        assertThatThrownBy(() -> input(" , ", "100.00", 1).validar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome da pessoa é obrigatório");
    }

    @Test
    void valorComMaisDeDuasCasasERecusado() {
        assertThatThrownBy(() -> input("Ana", "10.005", 1).validar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor do produto deve ter no máximo 2 casas decimais");
        assertThatNoException().isThrownBy(() -> input("Ana", "10.5000", 1).validar());
    }

    @Test
    void valorAcimaDoQueOBancoGuardaERecusadoTambemNoEstorno() {
        assertThat(mensagens(input("Ana", "9999999999999.99", 1))).isEmpty();
        assertThat(mensagens(input("Ana", "-9999999999999.99", 1))).isEmpty();
        assertThat(mensagens(input("Ana", "10000000000000.00", 1))).containsExactly("O valor do produto deve ser no máximo 9.999.999.999.999,99");
        assertThat(mensagens(input("Ana", "-10000000000000", 1))).containsExactly("O valor do produto deve ser no máximo 9.999.999.999.999,99");
    }

    @Test
    void zeroParcelasERecusado() {
        assertThat(mensagens(input("Ana", "100.00", 0))).containsExactly("O número de parcelas deve ser maior que zero");
    }

    @Test
    void ateCentoEVinteParcelasEAceitoEAcimaERecusado() {
        assertThat(mensagens(input("Ana", "100.00", 120))).isEmpty();
        assertThat(mensagens(input("Ana", "100.00", 121))).containsExactly("O número de parcelas deve ser no máximo 120");
        assertThat(mensagens(input("Ana", "100.00", 50_000_000))).containsExactly("O número de parcelas deve ser no máximo 120");
    }

    @Test
    void parcelasNegativasSaoRecusadas() {
        assertThat(mensagens(input("Ana", "100.00", -3))).containsExactly("O número de parcelas deve ser maior que zero");
    }

    @Test
    void numeroDeParcelasAusenteERecusadoComoErroDeValidacao() {
        assertThat(mensagens(input("Ana", "100.00", null))).containsExactly("O número de parcelas é obrigatório");
    }

    @Test
    void nomeDePessoaSoComVirgulasERecusadoComoErroDeValidacao() {
        assertThatThrownBy(() -> validarEDividir(input(",", "100.00", 1)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void nomeDePessoaSoComVirgulasEEspacosERecusadoComoErroDeValidacao() {
        assertThatThrownBy(() -> validarEDividir(input(" , , ", "100.00", 1)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void umaPessoaFicaComOValorInteiro() {
        List<CompraInput> partes = input("Ana", "100.00", 3).dividirEntrePessoas();

        assertThat(partes).hasSize(1);
        assertThat(partes.getFirst().nomePessoaCompra()).isEqualTo("Ana");
        assertThat(partes.getFirst().valorProduto()).isEqualByComparingTo("100.00");
    }

    @Test
    void divisaoExataEntreDuasPessoas() {
        List<CompraInput> partes = input("Ana,Bruno", "100.00", 1).dividirEntrePessoas();

        assertThat(partes).extracting(CompraInput::nomePessoaCompra).containsExactly("Ana", "Bruno");
        assertThat(partes).allSatisfy(p -> assertThat(p.valorProduto()).isEqualByComparingTo("50.00"));
    }

    @Test
    void centavosQueSobramNoRateioFicamComAPrimeiraPessoa() {
        List<CompraInput> partes = input("Ana,Bruno,Caio", "100.00", 1).dividirEntrePessoas();

        assertThat(partes).extracting(CompraInput::nomePessoaCompra).containsExactly("Ana", "Bruno", "Caio");
        assertThat(partes.get(0).valorProduto()).isEqualByComparingTo("33.34");
        assertThat(partes.get(1).valorProduto()).isEqualByComparingTo("33.33");
        assertThat(partes.get(2).valorProduto()).isEqualByComparingTo("33.33");
    }

    @Test
    void centavosQueSobramNoRateioDoEstornoFicamComAPrimeiraPessoa() {
        List<CompraInput> partes = input("Ana,Bruno,Caio", "-100.00", 1).dividirEntrePessoas();

        assertThat(partes.get(0).valorProduto()).isEqualByComparingTo("-33.34");
        assertThat(partes.get(1).valorProduto()).isEqualByComparingTo("-33.33");
        assertThat(partes.get(2).valorProduto()).isEqualByComparingTo("-33.33");
    }

    @Test
    void somaDoRateioFechaOValorTotal() {
        assertThat(soma(input("Ana,Bruno,Caio", "100.00", 1).dividirEntrePessoas())).isEqualByComparingTo("100.00");
        assertThat(soma(input("Ana,Bruno,Caio", "-100.00", 1).dividirEntrePessoas())).isEqualByComparingTo("-100.00");
        assertThat(soma(input("Ana,Bruno", "0.05", 1).dividirEntrePessoas())).isEqualByComparingTo("0.05");
    }

    private static BigDecimal soma(List<CompraInput> partes) {
        return partes.stream().map(CompraInput::valorProduto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void cadaParteMantemOsDemaisDadosDaCompra() {
        List<CompraInput> partes = input("Ana,Bruno", "100.00", 4).dividirEntrePessoas();

        assertThat(partes).allSatisfy(p -> {
            assertThat(p.nomeProduto()).isEqualTo("geladeira");
            assertThat(p.dataCompra()).isEqualTo(DATA);
            assertThat(p.numeroParcelas()).isEqualTo(4);
            assertThat(p.tipoLancamentoId()).isEqualTo(TIPO);
            assertThat(p.categoriaId()).isEqualTo(CATEGORIA);
        });
    }

    @Test
    void todasAsPartesEOsDadosDaCompraLevamAFaturaEscolhida() {
        YearMonth fatura = YearMonth.of(2026, 3);
        CompraInput input = new CompraInput("geladeira", new BigDecimal("100.00"), DATA, 1, "Ana,Bruno", TIPO, CATEGORIA, fatura);

        assertThat(input.dividirEntrePessoas()).hasSize(2).allSatisfy(p -> assertThat(p.primeiraFatura()).isEqualTo(fatura));
        assertThat(input.paraDados(null, null, null).primeiraFatura()).isEqualTo(fatura);
    }

    @Test
    void estornoDivididoEntrePessoasContinuaNegativo() {
        List<CompraInput> partes = input("Ana,Bruno", "-100.00", 1).dividirEntrePessoas();

        assertThat(partes).allSatisfy(p -> assertThat(p.valorProduto()).isEqualByComparingTo("-50.00"));
    }

    @Test
    void estornoDeUmaPessoaFicaComOValorInteiro() {
        List<CompraInput> partes = input("Ana", "-80.00", 1).dividirEntrePessoas();

        assertThat(partes).singleElement()
                .satisfies(p -> assertThat(p.valorProduto()).isEqualByComparingTo("-80.00"));
    }

    @Test
    void espacosEmVoltaDosNomesSaoRemovidos() {
        List<CompraInput> partes = input("  Ana ,  Bruno  ", "100.00", 1).dividirEntrePessoas();

        assertThat(partes).extracting(CompraInput::nomePessoaCompra).containsExactly("Ana", "Bruno");
    }

    @Test
    void virgulasSobrandoNaoContamComoPessoa() {
        List<CompraInput> partes = input("Ana,,Bruno,", "100.00", 1).dividirEntrePessoas();

        assertThat(partes).extracting(CompraInput::nomePessoaCompra).containsExactly("Ana", "Bruno");
        assertThat(partes).allSatisfy(p -> assertThat(p.valorProduto()).isEqualByComparingTo("50.00"));
    }

    @Test
    void mesmaPessoaRepetidaERecusada() {
        assertThatThrownBy(() -> input("Ana,Ana", "100.00", 1).dividirEntrePessoas())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A mesma pessoa aparece mais de uma vez na compra");
    }

    @Test
    void mesmaPessoaComMaiusculasEEspacosDiferentesERecusada() {
        assertThatThrownBy(() -> input("Ana, ANA ,Bruno", "100.00", 1).dividirEntrePessoas())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A mesma pessoa aparece mais de uma vez na compra");
    }

    @Test
    void nomeDoProdutoEmBrancoERecusado() {
        assertThat(mensagens(new CompraInput("  ", BigDecimal.TEN, DATA, 1, "Ana", TIPO, CATEGORIA, null))).containsExactly("O nome do produto é obrigatório");
    }

    @Test
    void cartaoAusenteERecusado() {
        assertThat(mensagens(new CompraInput("geladeira", BigDecimal.TEN, DATA, 1, "Ana", null, CATEGORIA, null))).containsExactly("O tipo de lançamento é obrigatório");
    }

    @Test
    void categoriaAusenteERecusada() {
        assertThat(mensagens(new CompraInput("geladeira", BigDecimal.TEN, DATA, 1, "Ana", TIPO, null, null))).containsExactly("Escolha a categoria da compra");
    }

    @Test
    void pessoaAusenteERecusada() {
        assertThat(mensagens(new CompraInput("geladeira", BigDecimal.TEN, DATA, 1, null, TIPO, CATEGORIA, null))).containsExactly("O nome da pessoa é obrigatório");
    }

    @Test
    void valorAusenteERecusado() {
        assertThat(mensagens(new CompraInput("geladeira", null, DATA, 1, "Ana", TIPO, CATEGORIA, null))).containsExactly("O valor do produto é obrigatório");
    }

    @Test
    void dataDaCompraAusenteERecusada() {
        assertThat(mensagens(new CompraInput("geladeira", BigDecimal.TEN, null, 1, "Ana", TIPO, CATEGORIA, null))).containsExactly("A data da compra é obrigatória");
    }

    @Test
    void dividirSemPessoaERecusado() {
        assertThatThrownBy(() -> new CompraInput("geladeira", BigDecimal.TEN, DATA, 1, null, TIPO, CATEGORIA, null).dividirEntrePessoas())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome da pessoa é obrigatório");
    }

    @Test
    void divisaoEmQueAlgumaParteFicariaComZeroERecusada() {
        assertThatThrownBy(() -> input("Ana,Bruno,Caio", "0.01", 1).dividirEntrePessoas())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor é pequeno demais para dividir entre 3 pessoas: alguma parte ficaria com R$ 0,00");
        assertThatThrownBy(() -> input("Ana,Bruno,Caio", "-0.02", 1).dividirEntrePessoas())
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void menorValorQueDaParaDividirDeixaUmCentavoParaCada() {
        List<CompraInput> partes = input("Ana,Bruno,Caio", "0.03", 1).dividirEntrePessoas();

        assertThat(partes).extracting(CompraInput::valorProduto)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("0.01"), new BigDecimal("0.01"), new BigDecimal("0.01"));
    }

    @Test
    void parcelamentoEmQueAlgumaParcelaFicariaComZeroERecusado() {
        assertThatThrownBy(() -> input("Ana", "0.01", 3).validar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor é pequeno demais para 3 parcelas: alguma parcela ficaria com R$ 0,00");
        assertThatThrownBy(() -> input("Ana", "-0.02", 3).validar())
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatNoException().isThrownBy(() -> input("Ana", "0.03", 3).validar());
    }

    @Test
    void divisaoParceladaEmQueAParteDeCadaUmNaoCobreAsParcelasERecusada() {
        CompraInput compra = input("Ana,Bruno", "0.05", 3);

        assertThatNoException().isThrownBy(compra::validar);
        assertThatThrownBy(compra::dividirEntrePessoas)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor é pequeno demais para 3 parcelas: alguma parcela ficaria com R$ 0,00");
        assertThatNoException().isThrownBy(() -> validarEDividir(input("Ana,Bruno", "0.06", 3)));
    }

    @Test
    void compraDeValorZeroERecusadaEEstornoContinuaValendo() {
        assertThatThrownBy(() -> input("Ana", "0.00", 1).validar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O valor do produto não pode ser zero");
        assertThatNoException().isThrownBy(() -> input("Ana", "-0.01", 1).validar());
    }

    @Test
    void paraDadosLevaOsCamposDaCompraEOsCadastrosEncontrados() {
        Pessoa ana = Login.pessoa(Login.ANA_ID, "Ana");
        TipoLancamento cartao = TipoLancamento.builder().id(TIPO).nome("NUBANK").build();
        Categorias mercado = Categorias.builder().id(CATEGORIA).nome("Mercado").build();

        DadosDaCompra dados = input("Ana", "100.00", 4).paraDados(ana, cartao, mercado);

        assertThat(dados.nomeProduto()).isEqualTo("geladeira");
        assertThat(dados.valorProduto()).isEqualByComparingTo("100.00");
        assertThat(dados.dataCompra()).isEqualTo(DATA);
        assertThat(dados.numeroParcelas()).isEqualTo(4);
        assertThat(dados.pessoa()).isSameAs(ana);
        assertThat(dados.cartao()).isSameAs(cartao);
        assertThat(dados.categoria()).isSameAs(mercado);
    }
}

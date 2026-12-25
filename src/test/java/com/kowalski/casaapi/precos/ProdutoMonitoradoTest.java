package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProdutoMonitoradoTest {

    private static final Instant AGORA = Instant.parse("2026-11-30T12:00:00Z");

    static ProdutoInput dados(String nome, Boolean ativo, BigDecimal alvo, BigDecimal minimo, Integer queda) {
        return new ProdutoInput(nome, ativo, "  iphone 17   pro max ", List.of("iPhone 17 Pro Max", "256 GB"),
                List.of("Vitrine"), alvo, minimo, queda);
    }

    @Test
    void novoProdutoComecaAtivoComQuedaPadraoETextoLimpo() {
        var p = ProdutoMonitorado.novo(dados("  iPhone  17 ", null, new BigDecimal("8999"), null, null), AGORA);

        assertThat(p.getNome()).isEqualTo("iPhone 17");
        assertThat(p.getTermoBusca()).isEqualTo("iphone 17 pro max");
        assertThat(p.isAtivo()).isTrue();
        assertThat(p.getQuedaPct()).isEqualTo((short) ProdutoMonitorado.QUEDA_PADRAO);
        assertThat(p.getDeveConter()).containsExactly("iphone 17 pro max", "256gb");
        assertThat(p.getNaoConter()).containsExactly("vitrine");
        assertThat(p.getCriadoEm()).isEqualTo(AGORA);
    }

    @Test
    void pausarMantemACriacaoEMudaAAtualizacao() {
        var p = ProdutoMonitorado.novo(dados("iPhone", true, null, null, 15), AGORA);
        Instant depois = AGORA.plusSeconds(60);

        p.atualizar(dados("iPhone", false, null, null, 15), depois);

        assertThat(p.isAtivo()).isFalse();
        assertThat(p.getQuedaPct()).isEqualTo((short) 15);
        assertThat(p.getCriadoEm()).isEqualTo(AGORA);
        assertThat(p.getAtualizadoEm()).isEqualTo(depois);
    }

    @Test
    void precoMinimoPrecisaFicarAbaixoDoAlvo() {
        assertThatThrownBy(() -> ProdutoMonitorado.novo(
                dados("iPhone", true, new BigDecimal("5000"), new BigDecimal("5000"), null), AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("menor que o preço-alvo");
    }

    private static ProdutoInput busca(String nome, String termo, List<String> deve, List<String> nao, String minimo) {
        return new ProdutoInput(nome, true, termo, deve, nao, new BigDecimal("9000"),
                minimo == null ? null : new BigDecimal(minimo), 10);
    }

    private static ProdutoMonitorado console() {
        return ProdutoMonitorado.novo(busca("Console", "console x", List.of("console", "1 TB"), List.of("usado"), "1000"), AGORA);
    }

    @Test
    void nomeAlvoQuedaPausaEFormaDeEscreverNaoMudamABusca() {
        var mesmo = new ProdutoInput("Outro nome", false, " console   x ", List.of("Console", "1TB"), List.of("USADO"),
                new BigDecimal("8000"), new BigDecimal("1000.00"), 30);

        assertThat(console().buscaIgualA(mesmo)).isTrue();
    }

    @Test
    void cadaCampoDoFiltroSozinhoMudaABusca() {
        List<String> deve = List.of("console", "1tb");
        List<String> nao = List.of("usado");

        assertThat(console().buscaIgualA(busca("Console", "console x", deve, nao, "1000"))).isTrue();
        assertThat(console().buscaIgualA(busca("Console", "console y", deve, nao, "1000"))).isFalse();
        assertThat(console().buscaIgualA(busca("Console", "console x", List.of("console"), nao, "1000"))).isFalse();
        assertThat(console().buscaIgualA(busca("Console", "console x", deve, List.of(), "1000"))).isFalse();
        assertThat(console().buscaIgualA(busca("Console", "console x", deve, nao, "1000.01"))).isFalse();
        assertThat(console().buscaIgualA(busca("Console", "console x", deve, nao, null))).isFalse();
    }

    @Test
    void semPrecoMinimoNosDoisLadosABuscaEhIgual() {
        var dados = busca("Console", "console x", List.of(), List.of(), null);

        assertThat(ProdutoMonitorado.novo(dados, AGORA).buscaIgualA(dados)).isTrue();
    }

    @Test
    void palavraDaBuscaOuDasObrigatoriasEhUsadaNaBuscaMesmoEmPedaco() {
        var produto = ProdutoMonitorado.novo(busca("Jogo", "jogo corrida", List.of("gta vi|grand theft"), List.of(), null), AGORA);

        assertThat(List.of("corrida", "corri", "grand", "theft", "vi")).allMatch(produto::usaNaBusca);
        assertThat(List.of("vitrine", "usado", "jogos")).noneMatch(produto::usaNaBusca);
    }

    @Test
    void proibirAcrescentaUmaVezSo() {
        var produto = console();
        Instant depois = AGORA.plusSeconds(60);

        produto.proibir("vitrine", depois);
        produto.proibir("vitrine", depois);

        assertThat(produto.getNaoConter()).containsExactly("usado", "vitrine");
        assertThat(produto.getAtualizadoEm()).isEqualTo(depois);
    }

    @Test
    void proibirRespeitaOLimiteDeTermos() {
        var cheio = ProdutoMonitorado.novo(busca("Console", "console", List.of(),
                IntStream.range(0, FiltroDeTitulo.MAX_TERMOS).mapToObj(i -> "t" + i).toList(), null), AGORA);

        assertThatThrownBy(() -> cheio.proibir("vitrine", AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Palavras proibidas: no máximo 15 termos");
    }

    @Test
    void definirAtivoSoMexeNaPausa() {
        var produto = console();
        Instant depois = AGORA.plusSeconds(60);

        produto.definirAtivo(false, depois);
        assertThat(produto.isAtivo()).isFalse();
        assertThat(produto.getAtualizadoEm()).isEqualTo(depois);
        produto.definirAtivo(true, depois);
        assertThat(produto.isAtivo()).isTrue();
        assertThat(produto.getNaoConter()).containsExactly("usado");
    }
}

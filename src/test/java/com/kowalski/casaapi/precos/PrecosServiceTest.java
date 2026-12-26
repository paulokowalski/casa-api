package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.AnuncioGuardado;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.Numeros;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.Robo;
import com.kowalski.casaapi.precos.PrecosDtos.FaixaDePrecos;
import com.kowalski.casaapi.precos.PrecosDtos.Oferta;
import com.kowalski.casaapi.precos.PrecosDtos.PalavraDoAnuncio;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.Vigia;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.kowalski.casaapi.comum.RelogioConfig.FUSO_DA_CASA;
import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PrecosServiceTest {

    private static final Instant AGORA = Instant.parse("2026-11-30T12:00:00Z");

    private final ProdutoMonitoradoRepository produtos = mock(ProdutoMonitoradoRepository.class);
    private final HistoricoDePrecosRepository historico = mock(HistoricoDePrecosRepository.class);
    private final CompraDeProdutoRepository compras = mock(CompraDeProdutoRepository.class);
    private final PrecosService service = new PrecosService(produtos, historico, compras, Clock.fixed(AGORA, ZoneOffset.UTC));

    private void historicoVazio() {
        when(historico.robo()).thenReturn(Optional.empty());
        when(historico.numeros()).thenReturn(Map.of());
        when(historico.falhasSeguidas()).thenReturn(Map.of());
        when(historico.pontos(any(Integer.class), any(Boolean.class))).thenReturn(Map.of());
        when(historico.alertas()).thenReturn(List.of());
        when(produtos.findAllByOrderByAtivoDescNomeAsc()).thenReturn(List.of());
    }

    @Test
    void painelAgrupaPorBuscaAteUmMesEPorDiaAlemDisso() {
        historicoVazio();

        assertThat(service.painel(-5)).satisfies(p -> {
            assertThat(p.dias()).isZero();
            assertThat(p.agrupamento()).isEqualTo("dia");
        });
        assertThat(service.painel(1).agrupamento()).isEqualTo("busca");
        assertThat(service.painel(PrecosService.DIAS_POR_BUSCA).agrupamento()).isEqualTo("busca");
        assertThat(service.painel(PrecosService.DIAS_POR_BUSCA + 1).agrupamento()).isEqualTo("dia");
        verify(historico).pontos(0, false);
        verify(historico).pontos(PrecosService.DIAS_POR_BUSCA, true);
    }

    @Test
    void painelSemRoboFicaDesatualizadoESemHorario() {
        historicoVazio();

        var painel = service.painel(7);

        assertThat(painel.geradoEm()).isNull();
        assertThat(painel.intervaloHoras()).isNull();
        assertThat(painel.desatualizado()).isTrue();
    }

    @Test
    void bancoForaDoArViraServicoIndisponivel() {
        when(historico.robo()).thenThrow(new DataAccessResourceFailureException("sem conexão"));

        assertThatThrownBy(() -> service.painel(7))
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("Histórico de preços indisponível (Postgres)");
    }

    @Test
    void criarRecusaNomeQueJaExisteIgnorandoEspacosExtras() {
        when(produtos.existsByNomeIgnoreCase("iPhone 17")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(ProdutoMonitoradoTest.dados("  iPhone   17 ", null, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe um produto chamado \"iPhone   17\"");
        verify(produtos, never()).save(any());
    }

    @Test
    void criarGravaQuandoONomeEstaLivre() {
        when(produtos.save(any())).thenAnswer(i -> com(i.getArgument(0), "id", 1L));

        var criado = service.criar(ProdutoMonitoradoTest.dados("iPhone 17", null, null, null, null));

        assertThat(criado.nome()).isEqualTo("iPhone 17");
        verify(produtos).save(any());
    }

    @Test
    void atualizarConfereONomeSoContraOsOutrosProdutos() {
        var produto = ProdutoMonitorado.novo(ProdutoMonitoradoTest.dados("iPhone 17", null, null, null, null), AGORA);
        when(produtos.findById(3L)).thenReturn(Optional.of(produto));
        when(produtos.existsByNomeIgnoreCaseAndIdNot("iPhone 17 Pro", 3L)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(3L, ProdutoMonitoradoTest.dados("iPhone 17 Pro", null, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(produtos, never()).existsByNomeIgnoreCase(any());
    }

    @Test
    void produtoQueNaoExisteResponde404() {
        when(produtos.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remover(9L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Produto 9 não encontrado");
        assertThatThrownBy(() -> service.atualizar(9L, ProdutoMonitoradoTest.dados("x", null, null, null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void removerApagaOProduto() {
        var produto = ProdutoMonitorado.novo(ProdutoMonitoradoTest.dados("iPhone 17", null, null, null, null), AGORA);
        when(produtos.findById(3L)).thenReturn(Optional.of(produto));

        service.remover(3L);

        verify(produtos).delete(produto);
    }

    private static Robo roboHa(int minutos, double intervaloHoras) {
        return new Robo(OffsetDateTime.ofInstant(AGORA.minusSeconds(minutos * 60L), ZoneOffset.UTC), intervaloHoras);
    }

    @Test
    void roboQueAindaNaoRodouEstaDesatualizado() {
        assertThat(PrecosService.desatualizado(null, AGORA)).isTrue();
    }

    @Test
    void roboEmDiaAteDuasRodadasMaisAFolga() {
        assertThat(PrecosService.desatualizado(roboHa(6 * 60 + 29, 3), AGORA)).isFalse();
        assertThat(PrecosService.desatualizado(roboHa(6 * 60 + 31, 3), AGORA)).isTrue();
    }

    @Test
    void intervaloZeradoUsaOPadrao() {
        assertThat(PrecosService.desatualizado(roboHa(60, 0), AGORA)).isFalse();
    }

    private static Numeros numerosHa(Duration idade, long buscasDaMedia) {
        var ultimo = new Oferta(OffsetDateTime.ofInstant(AGORA.minus(idade), ZoneOffset.UTC), new BigDecimal("900"),
                "LOJA E2E", "Eneba", "Console", "https://e2e.local/1", null);
        return new Numeros(ultimo, ultimo, new BigDecimal("990"), new BigDecimal("950"), buscasDaMedia, 40, List.of(ultimo));
    }

    @Test
    void precoValePorUmDiaOuQuatroIntervalosOQueForMaior() {
        assertThat(PrecosService.validadeDoPreco(null)).isEqualTo(Duration.ofHours(24));
        assertThat(PrecosService.validadeDoPreco(roboHa(1, 0))).isEqualTo(Duration.ofHours(24));
        assertThat(PrecosService.validadeDoPreco(roboHa(1, 3))).isEqualTo(Duration.ofHours(24));
        assertThat(PrecosService.validadeDoPreco(roboHa(1, 6))).isEqualTo(Duration.ofHours(24));
        assertThat(PrecosService.validadeDoPreco(roboHa(1, 6.5))).isEqualTo(Duration.ofHours(26));
        assertThat(PrecosService.validadeDoPreco(roboHa(1, 12))).isEqualTo(Duration.ofHours(48));
    }

    @Test
    void ultimoPrecoEhRecenteAteOLimiteExato() {
        Instant limite = AGORA.minus(Duration.ofHours(24));

        assertThat(PrecosService.resumo(numerosHa(Duration.ofHours(24), 8), limite, null, null).recente()).isTrue();
        assertThat(PrecosService.resumo(numerosHa(Duration.ofHours(24).plusSeconds(1), 8), limite, null, null).recente()).isFalse();
    }

    @Test
    void mediaSoApareceComOitoBuscasEmTrintaDias() {
        assertThat(PrecosService.resumo(numerosHa(Duration.ZERO, 7), AGORA, null, null)).satisfies(r -> {
            assertThat(r.media30Dias()).isNull();
            assertThat(r.buscasDaMedia()).isEqualTo(7);
            assertThat(r.buscas()).isEqualTo(40);
        });
        assertThat(PrecosService.resumo(numerosHa(Duration.ZERO, 8), AGORA, null, null).media30Dias()).isEqualByComparingTo("950");
    }

    @Test
    void painelJuntaIdadeFalhasEMinimoDaMediaEmCadaProduto() {
        historicoVazio();
        when(historico.robo()).thenReturn(Optional.of(roboHa(5, 12)));
        when(produtos.findAllByOrderByAtivoDescNomeAsc()).thenReturn(List.of(
                com(console(), "id", 1L), com(console(), "id", 2L), com(console(), "id", 3L)));
        when(historico.numeros()).thenReturn(Map.of(
                1L, numerosHa(Duration.ofHours(47), 8), 2L, numerosHa(Duration.ofHours(49), 8)));
        when(historico.falhasSeguidas()).thenReturn(Map.of(2L, 5));

        var painel = service.painel(30);

        assertThat(painel.minimoDaMedia()).isEqualTo(8);
        assertThat(painel.produtos()).extracting(p -> p.falhasSeguidas()).containsExactly(0, 5, 0);
        assertThat(painel.produtos().get(0).resumo().recente()).isTrue();
        assertThat(painel.produtos().get(1).resumo().recente()).isFalse();
        assertThat(painel.produtos().get(2).resumo()).isNull();
    }

    private static FaixaDePrecos faixa(String menor, int dias) {
        return new FaixaDePrecos(new BigDecimal(menor), new BigDecimal("990"), new BigDecimal("950.50"), dias);
    }

    private static ZonedDateTime inicioDoDia(int ano, int mes, int dia) {
        return ZonedDateTime.of(ano, mes, dia, 0, 0, 0, 0, FUSO_DA_CASA);
    }

    @Test
    void cadaProdutoTrazAFaixaDosUltimos30EDos90DiasContandoHojeQualquerQueSejaOPeriodoPedido() {
        historicoVazio();
        Instant dezDaNoiteDeTrintaDeNovembro = Instant.parse("2026-12-01T01:00:00Z");
        var painelDeNoite = new PrecosService(produtos, historico, compras, Clock.fixed(dezDaNoiteDeTrintaDeNovembro, FUSO_DA_CASA));
        when(produtos.findAllByOrderByAtivoDescNomeAsc()).thenReturn(List.of(
                com(console(), "id", 1L), com(console(), "id", 2L), com(console(), "id", 3L)));
        when(historico.numeros()).thenReturn(Map.of(
                1L, numerosHa(Duration.ZERO, 8), 2L, numerosHa(Duration.ofDays(40), 0)));
        when(historico.faixas(inicioDoDia(2026, 11, 1))).thenReturn(Map.of(1L, faixa("900", 30)));
        when(historico.faixas(inicioDoDia(2026, 9, 2))).thenReturn(Map.of(1L, faixa("850", 90), 2L, faixa("870", 5)));

        var lista = painelDeNoite.painel(7).produtos();

        assertThat(lista.get(0).resumo().trintaDias()).isEqualTo(faixa("900", 30));
        assertThat(lista.get(0).resumo().noventaDias()).isEqualTo(faixa("850", 90));
        assertThat(lista.get(1).resumo().trintaDias()).isNull();
        assertThat(lista.get(1).resumo().noventaDias()).isEqualTo(faixa("870", 5));
        assertThat(lista.get(2).resumo()).isNull();
    }

    private static ProdutoInput dadosDoConsole(String nome, String termo) {
        return new ProdutoInput(nome, true, termo, List.of("console", "1tb"), List.of("usado"), null, null, 10);
    }

    private static ProdutoMonitorado console() {
        return ProdutoMonitorado.novo(dadosDoConsole("Console", "console x"), AGORA.minusSeconds(60));
    }

    private ProdutoMonitorado consoleSalvo() {
        var produto = com(console(), "id", 3L);
        when(produtos.findById(3L)).thenReturn(Optional.of(produto));
        return produto;
    }

    @Test
    void mudarOFiltroFazORoboBuscarDeNovoEMudarONomeNao() {
        consoleSalvo();

        service.atualizar(3L, dadosDoConsole("Outro nome", "console x"));
        verify(historico, never()).esquecerEstado(anyLong());

        service.atualizar(3L, dadosDoConsole("Outro nome", "console y"));
        verify(historico).esquecerEstado(3L);
    }

    @Test
    void pausarERetomarNaoFazemORoboEsquecerOProduto() {
        var produto = consoleSalvo();

        assertThat(service.definirAtivo(3L, false).ativo()).isFalse();
        assertThat(produto.getAtualizadoEm()).isEqualTo(AGORA);
        assertThat(service.definirAtivo(3L, true).ativo()).isTrue();
        verify(historico, never()).esquecerEstado(anyLong());
    }

    @Test
    void pausarOuExcluirEncerraAVigiaERetomarOuEditarOProdutoAtivoNao() {
        consoleSalvo();
        service.definirAtivo(3L, true);
        service.atualizar(3L, dadosDoConsole("Console", "console x"));
        verify(compras, never()).encerrarVigia(anyLong());

        service.definirAtivo(3L, false);
        verify(compras, times(1)).encerrarVigia(3L);

        service.atualizar(3L, new ProdutoInput("Console", false, "console x", null, null, null, null, null));
        verify(compras, times(2)).encerrarVigia(3L);

        service.remover(3L);
        verify(compras, times(3)).encerrarVigia(3L);
    }

    @Test
    void painelTrazAVigiaSoDoProdutoCompradoPeloDiaDeBrasilia() {
        historicoVazio();
        var dezDaNoite = Instant.parse("2026-12-01T01:00:00Z");
        var vigia = new Vigia(new BigDecimal("1234.50"), LocalDate.of(2026, 11, 30));
        when(compras.vigias(LocalDate.of(2026, 11, 30))).thenReturn(Map.of(2L, vigia));
        when(produtos.findAllByOrderByAtivoDescNomeAsc()).thenReturn(List.of(com(console(), "id", 1L), com(console(), "id", 2L)));

        var painel = new PrecosService(produtos, historico, compras, Clock.fixed(dezDaNoite, FUSO_DA_CASA)).painel(30);

        assertThat(painel.produtos().get(0).vigia()).isNull();
        assertThat(painel.produtos().get(1).vigia()).isEqualTo(vigia);
    }

    private void anunciosGuardados() {
        when(historico.anuncios(3L)).thenReturn(List.of(
                new AnuncioGuardado("Console 1TB", 30),
                new AnuncioGuardado("Console 1TB Vitrine Azul", 4),
                new AnuncioGuardado("Console 1TB Azul · 5% de cashback (R$ 10,00 de volta)", 2),
                new AnuncioGuardado("Console 1TB Azul · 5% de cashback (R$ 11,00 de volta)", 3)));
    }

    @Test
    void cadaPalavraDoAnuncioErradoDizOQueTiraria() {
        consoleSalvo();
        anunciosGuardados();

        assertThat(service.palavrasDoAnuncio(3L, "Console 1TB Vitrine Azul")).containsExactly(
                new PalavraDoAnuncio("vitrine", 4, List.of("Console 1TB Vitrine Azul")),
                new PalavraDoAnuncio("azul", 9, List.of("Console 1TB Azul", "Console 1TB Vitrine Azul")));
    }

    @Test
    void anuncioSoComPalavrasDaBuscaNaoTemOQueProibir() {
        consoleSalvo();
        anunciosGuardados();

        assertThat(service.palavrasDoAnuncio(3L, "Console 1TB")).isEmpty();
    }

    @Test
    void anuncioQueNaoEstaGuardadoResponde404() {
        consoleSalvo();
        anunciosGuardados();

        assertThatThrownBy(() -> service.palavrasDoAnuncio(3L, "Outro"))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Anúncio não encontrado neste produto");
    }

    @Test
    void proibirPalavraApagaOsAnunciosEFazORoboBuscarDeNovo() {
        var produto = consoleSalvo();
        anunciosGuardados();
        when(historico.apagarAnuncios(anyLong(), anyList())).thenReturn(9L);

        assertThat(service.proibirPalavra(3L, " AZUL ").precosApagados()).isEqualTo(9);

        assertThat(produto.getNaoConter()).containsExactly("usado", "azul");
        verify(historico).apagarAnuncios(3L, List.of("Console 1TB Vitrine Azul",
                "Console 1TB Azul · 5% de cashback (R$ 10,00 de volta)",
                "Console 1TB Azul · 5% de cashback (R$ 11,00 de volta)"));
        verify(historico).esquecerEstado(3L);
    }

    @Test
    void palavraDoCashbackNaoEhDoAnuncio() {
        consoleSalvo();
        anunciosGuardados();

        assertThatThrownBy(() -> service.proibirPalavra(3L, "cashback")).hasMessage("Nenhum anúncio guardado tem \"cashback\"");
    }

    @Test
    void palavraQueNaoServeEhRecusadaSemApagarNada() {
        var produto = consoleSalvo();
        anunciosGuardados();

        for (var recusa : Map.of("vitrine azul", "Escolha uma palavra só, com pelo menos 2 letras",
                "a", "Escolha uma palavra só, com pelo menos 2 letras",
                "---", "Escolha uma palavra só, com pelo menos 2 letras",
                "1 TB", "\"1tb\" faz parte da busca deste produto e não pode ser proibida",
                "Console", "\"console\" faz parte da busca deste produto e não pode ser proibida",
                "rosa", "Nenhum anúncio guardado tem \"rosa\"").entrySet()) {
            assertThatThrownBy(() -> service.proibirPalavra(3L, recusa.getKey()))
                    .isInstanceOf(RegraDeNegocioException.class).hasMessage(recusa.getValue());
        }
        assertThat(produto.getNaoConter()).containsExactly("usado");
        verify(historico, never()).apagarAnuncios(anyLong(), anyList());
        verify(historico, never()).esquecerEstado(anyLong());
    }

    @Test
    void rotasDoProdutoQueNaoExisteRespondem404() {
        when(produtos.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.definirAtivo(9L, false)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.palavrasDoAnuncio(9L, "x")).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.proibirPalavra(9L, "azul")).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void bancoForaDoArNasPalavrasViraServicoIndisponivel() {
        when(produtos.findById(3L)).thenThrow(new DataAccessResourceFailureException("sem conexão"));

        assertThatThrownBy(() -> service.palavrasDoAnuncio(3L, "x")).isInstanceOf(ServicoIndisponivelException.class);
    }
}

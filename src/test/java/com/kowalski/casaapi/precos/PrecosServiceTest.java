package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.Robo;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PrecosServiceTest {

    private static final Instant AGORA = Instant.parse("2026-11-30T12:00:00Z");

    private final ProdutoMonitoradoRepository produtos = mock(ProdutoMonitoradoRepository.class);
    private final HistoricoDePrecosRepository historico = mock(HistoricoDePrecosRepository.class);
    private final PrecosService service = new PrecosService(produtos, historico, Clock.fixed(AGORA, ZoneOffset.UTC));

    private void historicoVazio() {
        when(historico.robo()).thenReturn(Optional.empty());
        when(historico.resumos()).thenReturn(Map.of());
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
}

package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CartaoServiceTest {

    final TipoLancamentoRepository cartoes = mock(TipoLancamentoRepository.class);
    final CompraRepository compras = mock(CompraRepository.class);
    final CartaoService service = new CartaoService(cartoes, compras);

    static TipoLancamento cartao(String nome, Integer dia) {
        return new TipoLancamento(UUID.randomUUID(), nome, dia);
    }

    @Test
    void criaComNomeLimpoEDiaDeVencimento() {
        when(cartoes.save(any())).thenAnswer(i -> i.getArgument(0));

        var r = service.criar(new CartaoInput("  NUBANK ", 10));

        assertThat(r.nome()).isEqualTo("NUBANK");
        assertThat(r.diaVencimento()).isEqualTo(10);
    }

    @Test
    void diaDeVencimentoEOpcionalMasVaiDe1A31() {
        when(cartoes.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThat(service.criar(new CartaoInput("INTER", null)).diaVencimento()).isNull();
        assertThatThrownBy(() -> service.criar(new CartaoInput("C6", 0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.criar(new CartaoInput("C6", 32))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoRepeteNomeNemAceitaVazio() {
        when(cartoes.existsByNomeIgnoreCase("nubank")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(new CartaoInput("nubank", 5))).hasMessageContaining("Já existe");
        assertThatThrownBy(() -> service.criar(new CartaoInput(" ", 5))).isInstanceOf(IllegalArgumentException.class);
        verify(cartoes, never()).save(any());
    }

    @Test
    void alteraODiaDeVencimento() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        service.atualizar(c.getId(), new CartaoInput("NUBANK", 12));

        assertThat(c.getDiaVencimento()).isEqualTo(12);
    }

    @Test
    void naoExcluiCartaoComCompras() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(compras.countByTipoLancamentoId(c.getId())).thenReturn(3L);

        assertThatThrownBy(() -> service.excluir(c.getId())).hasMessageContaining("3 compras");
        verify(cartoes, never()).delete(any());
    }

    @Test
    void excluiCartaoSemCompras() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        service.excluir(c.getId());

        verify(cartoes).delete(c);
    }

    @Test
    void cartaoInexistente() {
        assertThatThrownBy(() -> service.excluir(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void listaComAQuantidadeDeCompras() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findAllByOrderByNomeAsc()).thenReturn(List.of(c));
        when(compras.countByTipoLancamentoId(c.getId())).thenReturn(2L);

        assertThat(service.listar()).singleElement().satisfies(x -> assertThat(x.compras()).isEqualTo(2));
    }
}

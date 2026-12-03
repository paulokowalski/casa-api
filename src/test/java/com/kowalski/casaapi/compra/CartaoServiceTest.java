package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import com.kowalski.casaapi.comum.RelogioConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
    final CompraParcelaRepository parcelas = mock(CompraParcelaRepository.class);
    final FaturaPagaDoCartaoRepository pagamentos = mock(FaturaPagaDoCartaoRepository.class);
    final Clock relogio = Clock.fixed(Instant.parse("2026-12-03T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);
    final CartaoService service = new CartaoService(cartoes, compras, parcelas, pagamentos, relogio);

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

    static ParcelaDaFatura parcela(String produto, String vencimento, String valor) {
        return new ParcelaDaFatura(UUID.randomUUID(), produto, "PAULO", LocalDate.parse(vencimento).minusMonths(1),
                LocalDate.parse(vencimento), 1, 2, new BigDecimal(valor));
    }

    @Test
    void faturasAgrupamAsParcelasPeloMesDoVencimentoDoMaisRecenteParaOMaisAntigo() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(parcelas.parcelasDoCartao(c.getId())).thenReturn(List.of(
                parcela("TV", "2027-01-15", "100.00"),
                parcela("TV", "2026-12-15", "100.00"),
                parcela("SOFA", "2026-12-03", "50.50")));

        var faturas = service.faturas(c.getId());

        assertThat(faturas).extracting(f -> f.ano() + "-" + f.mes()).containsExactly("2027-1", "2026-12");
        assertThat(faturas.get(1).total()).isEqualByComparingTo("150.50");
        assertThat(faturas.get(1).parcelas()).extracting(ParcelaDaFatura::produto).containsExactly("TV", "SOFA");
    }

    @Test
    void cartaoSemComprasNaoTemFaturas() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        assertThat(service.faturas(c.getId())).isEmpty();
    }

    @Test
    void faturasDeCartaoInexistente() {
        assertThatThrownBy(() -> service.faturas(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void faturaTrazSeEstaPagaEADataDoPagamento() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(parcelas.parcelasDoCartao(c.getId())).thenReturn(List.of(
                parcela("TV", "2027-01-15", "100.00"),
                parcela("TV", "2026-12-15", "100.00")));
        when(pagamentos.findAllByIdCartaoId(c.getId())).thenReturn(List.of(
                new FaturaPagaDoCartao(new FaturaPagaDoCartao.Id(c.getId(), LocalDate.of(2026, 12, 1)), LocalDate.of(2026, 12, 10))));

        var faturas = service.faturas(c.getId());

        assertThat(faturas.get(0).paga()).isFalse();
        assertThat(faturas.get(0).dataPagamento()).isNull();
        assertThat(faturas.get(1).paga()).isTrue();
        assertThat(faturas.get(1).dataPagamento()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    void marcarComoPagaSemDataUsaHoje() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        var r = service.marcarFatura(c.getId(), LocalDate.of(2026, 12, 1), new SituacaoDaFaturaInput(true, null));

        assertThat(r.paga()).isTrue();
        assertThat(r.dataPagamento()).isEqualTo(LocalDate.of(2026, 12, 3));
        verify(pagamentos).save(argThat(p -> p.getId().equals(new FaturaPagaDoCartao.Id(c.getId(), LocalDate.of(2026, 12, 1)))
                && p.getDataPagamento().equals(LocalDate.of(2026, 12, 3))));
    }

    @Test
    void desmarcarApagaOPagamento() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        var r = service.marcarFatura(c.getId(), LocalDate.of(2026, 11, 1), new SituacaoDaFaturaInput(false, null));

        assertThat(r.paga()).isFalse();
        assertThat(r.dataPagamento()).isNull();
        verify(pagamentos).deleteById(new FaturaPagaDoCartao.Id(c.getId(), LocalDate.of(2026, 11, 1)));
        verify(pagamentos, never()).save(any());
    }

    @Test
    void naoMarcaFaturaDeCartaoInexistente() {
        assertThatThrownBy(() -> service.marcarFatura(UUID.randomUUID(), LocalDate.of(2026, 12, 1), new SituacaoDaFaturaInput(true, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(pagamentos, never()).save(any());
    }
}

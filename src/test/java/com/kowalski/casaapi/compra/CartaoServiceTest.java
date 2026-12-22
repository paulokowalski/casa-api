package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoResponse;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaEmAberto;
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
import static org.assertj.core.api.Assertions.tuple;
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
        return TipoLancamento.builder().id(UUID.randomUUID()).nome(nome).diaVencimento(dia).build();
    }

    @Test
    void pagamentosDosCartoesPorCartaoEMes() {
        UUID azul = UUID.randomUUID();
        var id = new FaturaPagaDoCartao.Id(azul, LocalDate.of(2026, 12, 1));
        when(pagamentos.findAllByIdCartaoIdInAndIdCompetenciaBetween(List.of(azul), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 1)))
                .thenReturn(List.of(new FaturaPagaDoCartao(id, LocalDate.of(2026, 12, 9))));

        assertThat(service.pagamentos(List.of(azul), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 1)))
                .containsExactly(java.util.Map.entry(id, LocalDate.of(2026, 12, 9)));
    }

    @Test
    void criaComNomeLimpoEDiaDeVencimento() {
        when(cartoes.save(any())).thenAnswer(i -> i.getArgument(0));

        var r = service.criar(new CartaoInput("  NUBANK ", null, 10));

        assertThat(r.nome()).isEqualTo("NUBANK");
        assertThat(r.diaVencimento()).isEqualTo(10);
    }

    @Test
    void diaDeVencimentoEOpcional() {
        when(cartoes.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThat(service.criar(new CartaoInput("INTER", null, null)).diaVencimento()).isNull();
    }

    @Test
    void naoRepeteNome() {
        when(cartoes.existsByNomeIgnoreCase("nubank")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(new CartaoInput("nubank", null, 5))).hasMessageContaining("Já existe");
        verify(cartoes, never()).save(any());
    }

    @Test
    void alteraODiaDeVencimento() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        service.atualizar(c.getId(), new CartaoInput("NUBANK", null, 12));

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
        TipoLancamento semCompras = cartao("INTER", 10);
        when(cartoes.findAllByOrderByNomeAsc()).thenReturn(List.of(semCompras, c));
        when(compras.quantidadePorCartao()).thenReturn(List.of(new ComprasDoCartao(c.getId(), 2)));

        assertThat(service.listar()).extracting(CartaoResponse::compras).containsExactly(0L, 2L);
        verify(compras, never()).countByTipoLancamentoId(any());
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

    @Test
    void diaDeVencimento1E31SaoAceitos() {
        when(cartoes.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThat(service.criar(new CartaoInput("INTER", null, 1)).diaVencimento()).isEqualTo(1);
        assertThat(service.criar(new CartaoInput("C6", null, 31)).diaVencimento()).isEqualTo(31);
    }

    @Test
    void atualizarLimpaONomeEAceitaOProprioNome() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        var r = service.atualizar(c.getId(), new CartaoInput("  NuBank ", null, null));

        assertThat(r.nome()).isEqualTo("NuBank");
        assertThat(c.getDiaVencimento()).isNull();
        verify(cartoes).existsByNomeIgnoreCaseAndIdNot("NuBank", c.getId());
    }

    @Test
    void atualizarNaoRepeteNomeDeOutroCartao() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(cartoes.existsByNomeIgnoreCaseAndIdNot("C6", c.getId())).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(c.getId(), new CartaoInput("C6", null, 5)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe um cartão com esse nome");
        assertThat(c.getNome()).isEqualTo("NUBANK");
    }

    @Test
    void atualizarCartaoInexistente() {
        assertThatThrownBy(() -> service.atualizar(UUID.randomUUID(), new CartaoInput("C6", null, 5)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void naoExcluiCartaoComUmaCompraEAMensagemFicaNoSingular() {
        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(compras.countByTipoLancamentoId(c.getId())).thenReturn(1L);

        assertThatThrownBy(() -> service.excluir(c.getId()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O cartão tem 1 compra e não pode ser excluído");
        verify(cartoes, never()).delete(any());
    }

    @Test
    void marcarComoPagaComDataInformadaUsaEssaData() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));

        var r = service.marcarFatura(c.getId(), LocalDate.of(2026, 11, 1), new SituacaoDaFaturaInput(true, LocalDate.of(2026, 11, 10)));

        assertThat(r.ano()).isEqualTo(2026);
        assertThat(r.mes()).isEqualTo(11);
        assertThat(r.dataPagamento()).isEqualTo(LocalDate.of(2026, 11, 10));
        verify(pagamentos).save(argThat(p -> p.getDataPagamento().equals(LocalDate.of(2026, 11, 10))));
    }

    @Test
    void estornoDiminuiOTotalDaFatura() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(parcelas.parcelasDoCartao(c.getId())).thenReturn(List.of(
                parcela("TV", "2026-12-15", "100.00"),
                parcela("ESTORNO TV", "2026-12-20", "-30.00")));

        assertThat(service.faturas(c.getId())).singleElement()
                .satisfies(f -> assertThat(f.total()).isEqualByComparingTo("70.00"));
    }

    @Test
    void faturasDeDezembroEJaneiroFicamSeparadasNaViradaDoAno() {
        TipoLancamento c = cartao("C6", 10);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(parcelas.parcelasDoCartao(c.getId())).thenReturn(List.of(
                parcela("TV", "2027-01-01", "10.00"),
                parcela("SOFA", "2026-12-31", "20.00")));

        assertThat(service.faturas(c.getId())).extracting(f -> f.ano() + "-" + f.mes() + "=" + f.total())
                .containsExactly("2027-1=10.00", "2026-12=20.00");
    }

    @Test
    void criarEAtualizarGravamEDevolvemOFechamento() {
        when(cartoes.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(service.criar(new CartaoInput("INTER", 25, 5)).diaFechamento()).isEqualTo(25);

        TipoLancamento c = cartao("NUBANK", 5);
        when(cartoes.findById(c.getId())).thenReturn(Optional.of(c));
        when(cartoes.findAllByOrderByNomeAsc()).thenReturn(List.of(c));

        assertThat(service.atualizar(c.getId(), new CartaoInput("NUBANK", 28, 5)).diaFechamento()).isEqualTo(28);
        assertThat(service.listar()).singleElement().satisfies(r -> assertThat(r.diaFechamento()).isEqualTo(28));
    }

    static final LocalDate DOZE_MESES_ATRAS = LocalDate.of(2025, 12, 1);

    static TotalDoCartaoNoMes totalNoMes(TipoLancamento c, int ano, int mes, String total) {
        return new TotalDoCartaoNoMes(ano, mes, c.getId(), c.getNome(), c.getDiaVencimento(), new BigDecimal(total));
    }

    static FaturaPagaDoCartao paga(TipoLancamento c, int ano, int mes) {
        LocalDate competencia = LocalDate.of(ano, mes, 1);
        return new FaturaPagaDoCartao(new FaturaPagaDoCartao.Id(c.getId(), competencia), competencia);
    }

    void totaisDosUltimosDozeMeses(TotalDoCartaoNoMes... totais) {
        when(parcelas.totaisDeTodosOsCartoesDesde(DOZE_MESES_ATRAS)).thenReturn(List.of(totais));
    }

    void pagasNosUltimosDozeMeses(FaturaPagaDoCartao... pagas) {
        when(pagamentos.findAllByIdCompetenciaGreaterThanEqual(DOZE_MESES_ATRAS)).thenReturn(List.of(pagas));
    }

    @Test
    void faturaEmAbertoEAMaisAntigaDeCadaCartao() {
        TipoLancamento azul = cartao("AZUL", 10);
        TipoLancamento verde = cartao("VERDE", 5);
        totaisDosUltimosDozeMeses(totalNoMes(azul, 2026, 12, "420.00"), totalNoMes(azul, 2027, 1, "90.00"),
                totalNoMes(verde, 2027, 1, "1530.40"), totalNoMes(verde, 2027, 2, "10.00"));

        assertThat(service.faturasEmAberto()).containsExactlyInAnyOrder(
                new FaturaEmAberto(azul.getId(), 2026, 12, new BigDecimal("420.00"), LocalDate.of(2026, 12, 10)),
                new FaturaEmAberto(verde.getId(), 2027, 1, new BigDecimal("1530.40"), LocalDate.of(2027, 1, 5)));
    }

    @Test
    void faturaPagaDaLugarASeguinteSoNoMesmoCartao() {
        TipoLancamento azul = cartao("AZUL", 10);
        TipoLancamento verde = cartao("VERDE", 5);
        totaisDosUltimosDozeMeses(totalNoMes(azul, 2026, 12, "420.00"), totalNoMes(verde, 2026, 12, "50.00"),
                totalNoMes(azul, 2027, 1, "90.00"));
        pagasNosUltimosDozeMeses(paga(azul, 2026, 12));

        assertThat(service.faturasEmAberto()).extracting(FaturaEmAberto::cartaoId, FaturaEmAberto::ano, FaturaEmAberto::mes)
                .containsExactlyInAnyOrder(tuple(azul.getId(), 2027, 1), tuple(verde.getId(), 2026, 12));
    }

    @Test
    void faturaZeradaOuComCreditoNaoFicaEmAberto() {
        TipoLancamento c = cartao("AZUL", 10);
        totaisDosUltimosDozeMeses(totalNoMes(c, 2026, 11, "0.00"), totalNoMes(c, 2026, 12, "-30.00"),
                totalNoMes(c, 2027, 1, "0.01"));

        assertThat(service.faturasEmAberto()).singleElement()
                .satisfies(f -> assertThat(f.mes()).isEqualTo(1));
    }

    @Test
    void cartaoComTudoPagoNaoTemFaturaEmAberto() {
        TipoLancamento c = cartao("AZUL", 10);
        totaisDosUltimosDozeMeses(totalNoMes(c, 2026, 12, "420.00"));
        pagasNosUltimosDozeMeses(paga(c, 2026, 12));

        assertThat(service.faturasEmAberto()).isEmpty();
    }

    @Test
    void vencimentoDaFaturaEmAbertoRespeitaMesCurtoECartaoSemVencimento() {
        TipoLancamento fimDoMes = cartao("AZUL", 31);
        TipoLancamento semVencimento = cartao("VERDE", null);
        totaisDosUltimosDozeMeses(totalNoMes(fimDoMes, 2027, 2, "10.00"), totalNoMes(semVencimento, 2027, 2, "20.00"));

        assertThat(service.faturasEmAberto()).extracting(FaturaEmAberto::cartaoId, FaturaEmAberto::vencimento)
                .containsExactlyInAnyOrder(tuple(fimDoMes.getId(), LocalDate.of(2027, 2, 28)), tuple(semVencimento.getId(), null));
    }

    @Test
    void semParcelasNaoHaFaturaEmAberto() {
        assertThat(service.faturasEmAberto()).isEmpty();
        verify(parcelas).totaisDeTodosOsCartoesDesde(DOZE_MESES_ATRAS);
    }
}

package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.pessoa.UsuarioAutenticado;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.precos.CompraDeProdutoRepository.NovaCompra;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static com.kowalski.casaapi.comum.RelogioConfig.FUSO_DA_CASA;
import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ComprasDeProdutoServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 26);
    private static final Instant DEZ_DA_NOITE = HOJE.atTime(22, 0).atZone(FUSO_DA_CASA).toInstant();
    private static final BigDecimal MEDIA = new BigDecimal("1300.00");

    private final CompraDeProdutoRepository compras = mock(CompraDeProdutoRepository.class);
    private final HistoricoDePrecosRepository historico = mock(HistoricoDePrecosRepository.class);
    private final PrecosService precos = mock(PrecosService.class);
    private final UsuarioLogado usuarioLogado = mock(UsuarioLogado.class);
    private final ComprasDeProdutoService service = new ComprasDeProdutoService(compras, historico, precos, usuarioLogado,
            Clock.fixed(DEZ_DA_NOITE, FUSO_DA_CASA));

    @BeforeEach
    void produtoEUsuario() {
        UsuarioAutenticado usuario = mock(UsuarioAutenticado.class);
        when(usuario.getPessoaId()).thenReturn(3L);
        when(usuarioLogado.atual()).thenReturn(usuario);
        var produto = ProdutoMonitorado.novo(ProdutoMonitoradoTest.dados("Produto Teste", null, null, null, null), DEZ_DA_NOITE);
        com(produto, "id", 7L);
        when(precos.definirAtivo(anyLong(), anyBoolean()))
                .thenReturn(PrecosDtos.ProdutoResponse.semHistorico(produto));
        when(historico.media(anyLong(), any(), any(), anyInt())).thenReturn(Optional.empty());
        when(compras.inserir(any())).thenReturn(40L);
    }

    private static CompraDeProdutoInput dados(LocalDate dia) {
        return new CompraDeProdutoInput(new BigDecimal("1234.50"), "Loja Teste", dia);
    }

    private CompraDeProduto gravada(Long produtoId, LocalDate dia, LocalDate vigiarAte) {
        var compra = new CompraDeProduto(40, produtoId, "Produto Teste", "Loja Teste", new BigDecimal("1234.50"), MEDIA, dia,
                vigiarAte);
        when(compras.buscar(40L)).thenReturn(Optional.of(compra));
        return compra;
    }

    private static ZonedDateTime inicioDe(LocalDate dia) {
        return dia.atStartOfDay(FUSO_DA_CASA);
    }

    @Test
    void registrarPausaOProdutoEGuardaQuemEAMediaDaEpoca() {
        when(historico.media(7L, inicioDe(LocalDate.of(2026, 11, 27)), inicioDe(LocalDate.of(2026, 12, 27)), 8))
                .thenReturn(Optional.of(MEDIA));
        CompraDeProduto compra = gravada(7L, HOJE, null);

        assertThat(service.registrar(new NovaCompraDeProdutoInput(7L, false, dados(HOJE)))).isEqualTo(compra);

        verify(precos).definirAtivo(7L, false);
        verify(compras).inserir(new NovaCompra(7L, "Produto Teste", dados(HOJE), MEDIA, 3L, null));
    }

    @Test
    void compraDeOutroDiaUsaAMediaDaqueleDiaEFicaSemMediaComPoucasBuscas() {
        LocalDate dia = LocalDate.of(2026, 10, 1);
        gravada(7L, dia, null);

        service.registrar(new NovaCompraDeProdutoInput(7L, false, dados(dia)));

        verify(historico).media(7L, inicioDe(LocalDate.of(2026, 9, 2)), inicioDe(LocalDate.of(2026, 10, 2)), 8);
        verify(compras).inserir(new NovaCompra(7L, "Produto Teste", dados(dia), null, 3L, null));
    }

    @Test
    void vigiarDeixaOProdutoAtivoEEncerraAVigiaAnteriorAntesDeGravarANova() {
        gravada(7L, HOJE, HOJE.plusDays(7));

        service.registrar(new NovaCompraDeProdutoInput(7L, true, dados(HOJE)));

        verify(precos).definirAtivo(7L, true);
        InOrder ordem = inOrder(compras);
        ordem.verify(compras).encerrarVigia(7L);
        ordem.verify(compras).inserir(new NovaCompra(7L, "Produto Teste", dados(HOJE), null, 3L, HOJE.plusDays(7)));
    }

    @Test
    void vigiaContaDaCompraEAceitaOUltimoDia() {
        LocalDate dia = HOJE.minusDays(7);
        gravada(7L, dia, HOJE);

        service.registrar(new NovaCompraDeProdutoInput(7L, true, dados(dia)));

        verify(compras).inserir(new NovaCompra(7L, "Produto Teste", dados(dia), null, 3L, HOJE));
    }

    @Test
    void compraDeMaisDeSeteDiasNaoAceitaVigiaMasPodeSerRegistradaSemEla() {
        LocalDate dia = HOJE.minusDays(8);
        gravada(7L, dia, null);

        assertThatThrownBy(() -> service.registrar(new NovaCompraDeProdutoInput(7L, true, dados(dia))))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A compra tem mais de 7 dias: a vigia já teria acabado");
        verifyNoInteractions(precos);
        assertThat(service.registrar(new NovaCompraDeProdutoInput(7L, false, dados(dia)))).isNotNull();
    }

    @Test
    void dataFuturaNaoRegistraNemPausaEHojeEODiaDeBrasilia() {
        assertThatThrownBy(() -> service.registrar(new NovaCompraDeProdutoInput(7L, false, dados(HOJE.plusDays(1)))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A data da compra não pode ser futura");
        verifyNoInteractions(precos, compras);
    }

    @Test
    void editarSemMudarODiaMantemAMediaEOPrazo() {
        LocalDate dia = HOJE.minusDays(2);
        gravada(7L, dia, dia.plusDays(7));
        var novos = new CompraDeProdutoInput(new BigDecimal("999.90"), "Outra Loja", dia);

        service.atualizar(40L, novos);

        verify(compras).atualizar(40L, novos, MEDIA, dia.plusDays(7));
        verify(historico, never()).media(anyLong(), any(), any(), anyInt());
        verify(precos, never()).definirAtivo(anyLong(), anyBoolean());
    }

    @Test
    void mudarODiaRefazAMediaEOPrazoEPausaNaHoraSeJaVenceu() {
        gravada(7L, HOJE, HOJE.plusDays(7));
        LocalDate dia = HOJE.minusDays(8);
        when(historico.media(7L, inicioDe(dia.minusDays(29)), inicioDe(dia.plusDays(1)), 8))
                .thenReturn(Optional.of(new BigDecimal("1111.00")));

        service.atualizar(40L, dados(dia));

        InOrder ordem = inOrder(compras);
        ordem.verify(compras).atualizar(40L, dados(dia), new BigDecimal("1111.00"), dia.plusDays(7));
        ordem.verify(compras).pausarVigiasVencidas(HOJE, DEZ_DA_NOITE);
    }

    @Test
    void mudarODiaDeCompraSemVigiaNaoCriaVigia() {
        gravada(7L, HOJE.minusDays(20), null);

        service.atualizar(40L, dados(HOJE));

        verify(compras).atualizar(40L, dados(HOJE), null, null);
    }

    @Test
    void compraComMaisDeUmAnoPodeSerCorrigidaSemMudarODia() {
        LocalDate dia = HOJE.minusDays(400);
        gravada(7L, dia, null);
        var corrigida = new CompraDeProdutoInput(new BigDecimal("999.90"), "Outra Loja", dia);

        service.atualizar(40L, corrigida);

        verify(compras).atualizar(40L, corrigida, MEDIA, null);
    }

    @Test
    void compraComMaisDeUmAnoNaoMudaParaOutroDiaAntigo() {
        gravada(7L, HOJE.minusDays(400), null);

        assertThatThrownBy(() -> service.atualizar(40L, dados(HOJE.minusDays(401))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Confira o ano da compra");
        verify(compras, never()).atualizar(anyLong(), any(), any(), any());
    }

    @Test
    void produtoExcluidoMantemAMediaAteODiaMudar() {
        gravada(null, HOJE, null);

        service.atualizar(40L, dados(HOJE));
        verify(compras).atualizar(40L, dados(HOJE), MEDIA, null);

        service.atualizar(40L, dados(HOJE.minusDays(1)));
        verify(compras).atualizar(40L, dados(HOJE.minusDays(1)), null, null);
        verify(historico, never()).media(anyLong(), any(), any(), anyInt());
    }

    @Test
    void editarConfereADataENaoAchaCompraDesconhecida() {
        gravada(7L, HOJE, null);
        assertThatThrownBy(() -> service.atualizar(40L, dados(HOJE.plusDays(1))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A data da compra não pode ser futura");
        assertThatThrownBy(() -> service.atualizar(9L, dados(HOJE)))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Compra 9 não encontrada");
        verify(compras, never()).atualizar(anyLong(), any(), any(), any());
    }

    @Test
    void desfazerApagaSemMexerNoProdutoEASegundaVezDizQueNaoExiste() {
        when(compras.remover(40L)).thenReturn(true, false);

        service.desfazer(40L);

        verifyNoInteractions(precos);
        assertThatThrownBy(() -> service.desfazer(40L))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Compra 40 não encontrada");
    }

    @Test
    void listarDevolveAsComprasOuDizQueOBancoEstaFora() {
        var compra = gravada(7L, HOJE, null);
        when(compras.todas()).thenReturn(List.of(compra)).thenThrow(new DataAccessResourceFailureException("sem conexão"));

        assertThat(service.listar()).containsExactly(compra);
        assertThatThrownBy(service::listar).isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("Produtos comprados indisponíveis (Postgres)");
    }

    @Test
    void tarefaPausaAsVencidasPeloDiaDeBrasiliaEFalhaDoBancoFicaSoNoLog() {
        when(compras.pausarVigiasVencidas(HOJE, DEZ_DA_NOITE)).thenReturn(1)
                .thenThrow(new DataAccessResourceFailureException("sem conexão"));

        service.pausarVigiasVencidas();

        verify(compras).pausarVigiasVencidas(HOJE, DEZ_DA_NOITE);
        assertThatCode(service::pausarVigiasVencidas).doesNotThrowAnyException();
    }
}

package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.agenda.AgendaDtos.CompromissoInput;
import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.agenda.Alerta;
import com.kowalski.casaapi.agenda.MinhaAgendaService;
import com.kowalski.casaapi.agenda.Repeticao;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.passagens.CompraDePassagemRepository.NovaCompra;
import com.kowalski.casaapi.passagens.Trecho.Par;
import com.kowalski.casaapi.pessoa.UsuarioAutenticado;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.passagens.RotasDeTeste.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ComprasDePassagemServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Instant AGORA = HOJE.atTime(12, 0).atZone(FUSO).toInstant();
    private static final OffsetDateTime DIA_DA_COMPRA = OffsetDateTime.parse("2026-11-02T01:00:00Z");
    private static final UUID COMPROMISSO = UUID.randomUUID();
    private static final LocalDate IDA = LocalDate.of(2027, 3, 10);
    private static final LocalDate VOLTA = LocalDate.of(2027, 3, 17);
    private static final Viagem MARCADA = new Viagem("AAA", "BBB", IDA, VOLTA);

    private final CompraDePassagemRepository repository = mock(CompraDePassagemRepository.class);
    private final RotasPassagemService rotas = mock(RotasPassagemService.class);
    private final PassagensService painel = mock(PassagensService.class);
    private final MinhaAgendaService agenda = mock(MinhaAgendaService.class);
    private final UsuarioLogado usuarioLogado = mock(UsuarioLogado.class);
    private final ComprasDePassagemService service = new ComprasDePassagemService(repository, rotas, painel, agenda,
            usuarioLogado, TransactionOperations.withoutTransaction(), Clock.fixed(AGORA, FUSO));

    @BeforeEach
    void rotaEUsuario() {
        UsuarioAutenticado usuario = mock(UsuarioAutenticado.class);
        when(usuario.getPessoaId()).thenReturn(3L);
        when(usuarioLogado.atual()).thenReturn(usuario);
        when(rotas.definirAtiva(7L, false)).thenReturn(Map.of("id", 7, "nome", "Rota Teste"));
        when(painel.mediaDoPar(any(), any())).thenReturn(Optional.empty());
        when(repository.inserir(any())).thenReturn(40L);
        ItemAgenda criado = item("Viagem AAA → BBB", Alerta.NO_DIA);
        when(agenda.criar(any())).thenReturn(criado);
    }

    private static CompraInput dados(String destino, LocalDate ida, LocalDate volta) {
        return new CompraInput("AAA", destino, ida, volta, "Cia Teste", new BigDecimal("1234.50"));
    }

    private CompraDePassagem gravada(UUID compromisso, boolean minha) {
        return gravada(compromisso, minha, compromisso == null ? null : MARCADA);
    }

    private CompraDePassagem gravada(UUID compromisso, boolean minha, Viagem naAgenda) {
        var compra = new CompraDePassagem(40, "Rota Teste", "AAA", "BBB", IDA, VOLTA, "Cia Teste", new BigDecimal("1234.50"),
                1500, DIA_DA_COMPRA, minha, compromisso, naAgenda);
        when(repository.buscar(40L, 3L)).thenReturn(Optional.of(compra));
        return compra;
    }

    private static ItemAgenda item(String titulo, Alerta alerta) {
        return new ItemAgenda("compromisso:1", TipoItem.COMPROMISSO, IDA.minusDays(1), LocalTime.of(9, 0), titulo,
                "Levar documentos", "Aeroporto", null, false, COMPROMISSO, alerta, "/agenda", VOLTA.plusDays(1), Repeticao.NAO,
                null, null, null);
    }

    private static CompromissoInput compromisso(String titulo, LocalDate data, LocalDate dataFim, Alerta alerta) {
        return new CompromissoInput(titulo, data, LocalTime.of(9, 0), "Aeroporto", "Levar documentos", alerta, dataFim,
                Repeticao.NAO, null);
    }

    @Test
    void registrarPausaARotaEGravaQuemQuandoEAMediaDaEpoca() {
        when(painel.mediaDoPar(new Par("Rota Teste", "AAA", "BBB"), AGORA)).thenReturn(Optional.of(1500));
        CompraInput dados = dados("BBB", IDA, null);
        CompraDePassagem compra = gravada(null, false);

        CompraGravada resposta = service.registrar(new NovaCompraInput(7L, false, dados));

        verify(rotas).definirAtiva(7L, false);
        verify(repository).inserir(new NovaCompra(7L, "Rota Teste", dados, 1500, 3L, AGORA));
        verifyNoInteractions(agenda);
        assertThat(resposta).isEqualTo(new CompraGravada(compra, false));
    }

    @Test
    void semBuscasSuficientesACompraFicaSemMedia() {
        gravada(null, false);
        service.registrar(new NovaCompraInput(7L, false, dados("BBB", IDA, null)));
        verify(repository).inserir(new NovaCompra(7L, "Rota Teste", dados("BBB", IDA, null), null, 3L, AGORA));
    }

    @Test
    void naAgendaVaiDaIdaAteAVoltaEFicaLigadoACompra() {
        gravada(COMPROMISSO, true);

        CompraGravada resposta = service.registrar(new NovaCompraInput(7L, true, dados("BBB", IDA, VOLTA)));

        verify(agenda).criar(new CompromissoInput("Viagem AAA → BBB", IDA, null, null, null, null, VOLTA));
        InOrder ordem = inOrder(repository);
        ordem.verify(repository).inserir(any());
        ordem.verify(repository).ligarCompromisso(40L, COMPROMISSO, MARCADA);
        ordem.verify(repository).buscar(40L, 3L);
        assertThat(resposta.falhouNaAgenda()).isFalse();
    }

    @Test
    void agendaForaDoArNaoPerdeACompra() {
        CompraDePassagem compra = gravada(null, false);
        when(agenda.criar(any())).thenThrow(new DataAccessResourceFailureException("fora do ar"));

        CompraGravada resposta = service.registrar(new NovaCompraInput(7L, true, dados("BBB", IDA, null)));

        verify(repository, never()).ligarCompromisso(anyLong(), any(), any());
        assertThat(resposta).isEqualTo(new CompraGravada(compra, true));
    }

    @Test
    void dadosErradosOuRotaInexistenteNaoGravamNada() {
        assertThatThrownBy(() -> service.registrar(new NovaCompraInput(7L, true, dados("BBB", IDA, IDA.minusDays(1)))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A volta não pode ser antes da ida");
        verifyNoInteractions(rotas);

        when(rotas.definirAtiva(9L, false)).thenThrow(new RecursoNaoEncontradoException("Rota 9 não encontrada"));
        assertThatThrownBy(() -> service.registrar(new NovaCompraInput(9L, true, dados("BBB", IDA, null))))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(repository, never()).inserir(any());
        verifyNoInteractions(agenda);
    }

    @Test
    void editarSoOValorMantemAMediaEOCompromisso() {
        gravada(COMPROMISSO, true);

        CompraGravada resposta = service.atualizar(40L, dados("BBB", IDA, VOLTA));

        verify(repository).atualizar(40L, dados("BBB", IDA, VOLTA), 1500);
        verify(painel, never()).mediaDoPar(any(), any());
        verifyNoInteractions(agenda);
        assertThat(resposta.falhouNaAgenda()).isFalse();
    }

    @Test
    void trocarOTrechoRefazAMediaDoDiaDaCompraEOTituloDoCompromisso() {
        gravada(COMPROMISSO, true);
        when(painel.mediaDoPar(new Par("Rota Teste", "AAA", "CCC"), DIA_DA_COMPRA.toInstant())).thenReturn(Optional.of(900));
        ItemAgenda marcado = item("Viagem AAA → BBB", Alerta.NA_VESPERA);
        when(agenda.buscar(COMPROMISSO)).thenReturn(marcado);

        service.atualizar(40L, dados("CCC", IDA, VOLTA));

        verify(repository).atualizar(40L, dados("CCC", IDA, VOLTA), 900);
        verify(agenda).atualizar(COMPROMISSO,
                compromisso("Viagem AAA → CCC", IDA.minusDays(1), VOLTA.plusDays(1), Alerta.NA_VESPERA));
        verify(repository).ligarCompromisso(40L, COMPROMISSO, new Viagem("AAA", "CCC", IDA, VOLTA));
    }

    @Test
    void trocarAsDatasMudaSoAsDatasDoCompromisso() {
        gravada(COMPROMISSO, true);
        ItemAgenda marcado = item("Férias", Alerta.NENHUM);
        when(agenda.buscar(COMPROMISSO)).thenReturn(marcado);

        service.atualizar(40L, dados("BBB", IDA.plusDays(2), VOLTA));
        verify(agenda).atualizar(COMPROMISSO, compromisso("Férias", IDA.plusDays(2), VOLTA, Alerta.NENHUM));

        service.atualizar(40L, dados("BBB", IDA, null));
        verify(agenda).atualizar(COMPROMISSO, compromisso("Férias", IDA, null, Alerta.NENHUM));
    }

    @Test
    void agendaQueFalhaAoEditarNaoDesfazAEdicao() {
        gravada(COMPROMISSO, false);
        when(agenda.buscar(COMPROMISSO)).thenThrow(new RecursoNaoEncontradoException("Compromisso não encontrado"));

        CompraGravada resposta = service.atualizar(40L, dados("BBB", IDA, null));

        verify(repository).atualizar(40L, dados("BBB", IDA, null), 1500);
        verify(repository, never()).ligarCompromisso(anyLong(), any(), any());
        assertThat(resposta.falhouNaAgenda()).isTrue();
    }

    @Test
    void salvarDeNovoDepoisDaFalhaAtualizaAAgendaOuAvisaOutraVez() {
        gravada(COMPROMISSO, true, new Viagem("AAA", "BBB", IDA.minusDays(5), null));
        when(agenda.buscar(COMPROMISSO)).thenThrow(new DataAccessResourceFailureException("fora do ar"));
        assertThat(service.atualizar(40L, dados("BBB", IDA, VOLTA)).falhouNaAgenda()).isTrue();

        ItemAgenda marcado = item("Viagem AAA → BBB", Alerta.NO_DIA);
        doReturn(marcado).when(agenda).buscar(COMPROMISSO);
        assertThat(service.atualizar(40L, dados("BBB", IDA, VOLTA)).falhouNaAgenda()).isFalse();
        verify(agenda).atualizar(COMPROMISSO, compromisso("Viagem AAA → BBB", IDA, VOLTA, Alerta.NO_DIA));
        verify(repository).ligarCompromisso(40L, COMPROMISSO, MARCADA);
    }

    @Test
    void trocarSoOTrechoDepoisDaFalhaNasDatasLevaTambemAsDatas() {
        gravada(COMPROMISSO, true, new Viagem("AAA", "BBB", IDA.minusDays(5), null));
        ItemAgenda marcado = item("Viagem AAA → BBB", Alerta.NO_DIA);
        when(agenda.buscar(COMPROMISSO)).thenReturn(marcado);

        service.atualizar(40L, dados("CCC", IDA, VOLTA));

        verify(agenda).atualizar(COMPROMISSO, compromisso("Viagem AAA → CCC", IDA, VOLTA, Alerta.NO_DIA));
    }

    @Test
    void depoisDaFalhaNoTrechoOTituloAutomaticoAindaEReconhecido() {
        gravada(COMPROMISSO, true, new Viagem("AAA", "EEE", IDA, VOLTA));
        ItemAgenda marcado = item("Viagem AAA → EEE", Alerta.NO_DIA);
        when(agenda.buscar(COMPROMISSO)).thenReturn(marcado);

        service.atualizar(40L, dados("CCC", IDA, VOLTA));

        verify(agenda).atualizar(COMPROMISSO,
                compromisso("Viagem AAA → CCC", IDA.minusDays(1), VOLTA.plusDays(1), Alerta.NO_DIA));
    }

    @Test
    void voltarACompraParaOQueAAgendaJaTemNaoMexeNoCompromisso() {
        gravada(COMPROMISSO, true, new Viagem("AAA", "CCC", IDA, null));

        assertThat(service.atualizar(40L, dados("CCC", IDA, null)).falhouNaAgenda()).isFalse();

        verifyNoInteractions(agenda);
    }

    @Test
    void compraSemCompromissoEditaAsDatasSemProcurarAAgenda() {
        gravada(null, false);
        assertThat(service.atualizar(40L, dados("BBB", IDA, null)).falhouNaAgenda()).isFalse();
        verifyNoInteractions(agenda);
    }

    @Test
    void aIdaEConferidaPeloDiaDaCompraNoFusoDaCasa() {
        gravada(null, false);
        assertThatThrownBy(() -> service.atualizar(40L, dados("BBB", LocalDate.of(2025, 10, 31), null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Confira o ano da ida");
        service.atualizar(40L, dados("BBB", LocalDate.of(2025, 11, 1), null));
        verify(repository).atualizar(40L, dados("BBB", LocalDate.of(2025, 11, 1), null), 1500);
    }

    @Test
    void desfazerSoTiraDaAgendaQuandoPedidoEDeQuemComprou() {
        gravada(COMPROMISSO, true);
        service.desfazer(40L, false);
        verifyNoInteractions(agenda);
        service.desfazer(40L, true);
        verify(agenda).excluir(COMPROMISSO);

        UUID deOutraPessoa = UUID.randomUUID();
        gravada(deOutraPessoa, false);
        service.desfazer(40L, true);
        verify(agenda, never()).excluir(deOutraPessoa);
        verify(repository, times(3)).remover(40L);
        verifyNoInteractions(rotas);
    }

    @Test
    void seAAgendaFalhaAoDesfazerACompraContinua() {
        gravada(COMPROMISSO, true);
        doThrow(new DataAccessResourceFailureException("fora do ar")).when(agenda).excluir(COMPROMISSO);
        assertThatThrownBy(() -> service.desfazer(40L, true)).isInstanceOf(DataAccessResourceFailureException.class);
        verify(repository, never()).remover(anyLong());
    }

    @Test
    void compraInexistenteDa404() {
        when(repository.buscar(99L, 3L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.atualizar(99L, dados("BBB", IDA, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Compra 99 não encontrada");
        assertThatThrownBy(() -> service.desfazer(99L, true)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void listarTrazAsComprasEAvisaSeOBancoCaiu() {
        CompraDePassagem compra = gravada(null, false);
        when(repository.todas(3L)).thenReturn(List.of(compra));
        assertThat(service.listar()).containsExactly(compra);

        when(repository.todas(3L)).thenThrow(new DataAccessResourceFailureException("fora do ar"));
        assertThatThrownBy(service::listar).isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("Passagens compradas indisponíveis (Postgres)");
    }
}

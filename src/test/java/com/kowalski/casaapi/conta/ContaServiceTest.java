package com.kowalski.casaapi.conta;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RelogioConfig;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.Instant;

import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.categoria.CategoriaService;
import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

class ContaServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);

    private final ContaRepository contaRepository = mock(ContaRepository.class);
    private final ContaLancamentoRepository lancamentoRepository = mock(ContaLancamentoRepository.class);
    private final PessoaService pessoaService = mock(PessoaService.class);
    private final CategoriaService categoriaService = mock(CategoriaService.class);
    private final ContaService service = new ContaService(
            contaRepository, lancamentoRepository, pessoaService, categoriaService, new UsuarioLogado(), RELOGIO);

    private final Pessoa ana = Login.pessoa(Login.ANA_ID, "ANA");
    private final Pessoa bruno = Login.pessoa(Login.BRUNO_ID, "BRUNO");
    private final List<ContaLancamento> gravados = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Login.comoAna();
        when(pessoaService.referencia(Login.ANA_ID)).thenReturn(ana);
        when(pessoaService.referencia(Login.BRUNO_ID)).thenReturn(bruno);
        when(contaRepository.save(any())).thenAnswer(i -> {
            Conta c = i.getArgument(0);
            if (c.getId() == null) com(c, "id", UUID.randomUUID());
            return c;
        });
        when(lancamentoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        doAnswer(i -> gravados.add(i.getArgument(0))).when(lancamentoRepository).inserirSeNaoExistir(any(ContaLancamento.class));
        when(lancamentoRepository.doPeriodo(anyCollection(), any(), any())).thenAnswer(i -> new ArrayList<>(gravados));
    }

    @AfterEach
    void tearDown() {
        Login.sair();
    }

    private static ContaInput input(Long pessoaId, TipoConta tipo, String inicio, String fim, Integer parcelaInicial,
                                    Integer total, boolean variavel, boolean debito) {
        return new ContaInput(pessoaId, null, " Financiamento ", tipo, new BigDecimal("100.00"), 31, inicio, fim,
                parcelaInicial, total, null, variavel, debito);
    }

    private Conta conta(Pessoa dono, TipoConta tipo, LocalDate inicio, LocalDate fim) {
        Conta c = new Conta();
        com(c, "id", UUID.randomUUID());
        com(c, "pessoa", dono);
        com(c, "descricao", "CONTA");
        com(c, "tipo", tipo);
        com(c, "valor", new BigDecimal("100.00"));
        com(c, "diaVencimento", 31);
        com(c, "competenciaInicio", inicio);
        com(c, "competenciaFim", fim);
        when(contaRepository.findById(c.getId())).thenReturn(Optional.of(c));
        return c;
    }


    @Test
    void contaNovaGuardaADataDeCadastroDoRelogio() {
        service.criar(input(Login.ANA_ID, TipoConta.RECORRENTE, "2026-05", null, null, null, false, false));

        verify(contaRepository).save(argThat(c -> c.getDataCadastro().equals(LocalDateTime.now(RELOGIO))));
    }

    @Test
    void parceladaCalculaOUltimoMesPelasParcelasQueFaltam() {
        ContaResponse r = service.criar(input(Login.ANA_ID, TipoConta.PARCELADA, "2026-01", null, 24, 48, false, false));

        assertThat(r.descricao()).isEqualTo("Financiamento");
        assertThat(r.competenciaInicio()).isEqualTo("2026-01");
        assertThat(r.competenciaFim()).isEqualTo("2028-01");
        assertThat(r.parcelaInicial()).isEqualTo(24);
        assertThat(r.totalParcelas()).isEqualTo(48);
    }

    @Test
    void parceladaSemParcelaInicialComecaNaPrimeira() {
        ContaResponse r = service.criar(input(Login.ANA_ID, TipoConta.PARCELADA, "2099-01", null, null, 3, false, false));

        assertThat(r.parcelaInicial()).isEqualTo(1);
        assertThat(r.competenciaFim()).isEqualTo("2099-03");
        assertThat(r.parcelasRestantes()).isEqualTo(3);
        assertThat(r.saldoRestante()).isEqualByComparingTo("300.00");
        assertThat(r.parcelaAtual()).isNull();
    }

    @Test
    void unicaTerminaNoMesmoMesERecorrenteRespeitaOFim() {
        assertThat(service.criar(input(Login.ANA_ID, TipoConta.UNICA, "2026-05", "2027-01", null, null, false, false))
                .competenciaFim()).isEqualTo("2026-05");
        assertThat(service.criar(input(Login.ANA_ID, TipoConta.RECORRENTE, "2026-05", null, null, null, false, false))
                .competenciaFim()).isNull();
        assertThatThrownBy(() -> service.criar(input(Login.ANA_ID, TipoConta.RECORRENTE, "2026-05", "2026-04", null, null, false, false)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void validaOsDadosDaConta() {
        assertThatThrownBy(() -> service.criar(new ContaInput(Login.ANA_ID, null, "x", TipoConta.UNICA, BigDecimal.ZERO, 10,
                "2026-01", null, null, null, null, false, false))).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.criar(new ContaInput(Login.ANA_ID, null, "x", TipoConta.UNICA, BigDecimal.ONE, 32,
                "2026-01", null, null, null, null, false, false))).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.criar(new ContaInput(Login.ANA_ID, null, "x", TipoConta.UNICA, BigDecimal.ONE, 10,
                "jan/2026", null, null, null, null, false, false))).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.criar(input(Login.ANA_ID, TipoConta.PARCELADA, "2026-01", null, 5, 4, false, false)))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(contaRepository, never()).save(any());
    }

    @Test
    void usuarioNaoCriaContaParaOutraPessoaMasAdminSim() {
        assertThatThrownBy(() -> service.criar(input(Login.BRUNO_ID, TipoConta.UNICA, "2026-01", null, null, null, false, false)))
                .isInstanceOf(AccessDeniedException.class);

        Login.comoAdmin();
        assertThat(service.criar(input(Login.BRUNO_ID, TipoConta.UNICA, "2026-01", null, null, null, false, false)).pessoaId())
                .isEqualTo(Login.BRUNO_ID);
    }

    @Test
    void contaDeOutraPessoaNaoEEncontrada() {
        Conta doBruno = conta(bruno, TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null);

        assertThatThrownBy(() -> service.excluir(doBruno.getId(), null)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.editar(doBruno.getId(), input(Login.ANA_ID, TipoConta.UNICA, "2026-01", null, null, null, false, false), null))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(contaRepository, never()).delete(any());
    }

    @Test
    void excluirSemDataApagaTudoEComDataEncerraAConta() {
        Conta inteira = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null);
        service.excluir(inteira.getId(), null);
        verify(contaRepository).delete(inteira);

        Conta parcial = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null);
        service.excluir(parcial.getId(), LocalDate.of(2026, 6, 1));
        assertThat(parcial.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 5, 1));
        verify(lancamentoRepository).removerNaoPagosAPartirDe(parcial.getId(), LocalDate.of(2026, 6, 1));
        verify(contaRepository, never()).delete(parcial);
    }

    @Test
    void editarRegeraOsMesesNaoPagos() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null);

        service.editar(c.getId(), input(Login.ANA_ID, TipoConta.RECORRENTE, "2026-01", "2026-12", null, null, false, false),
                LocalDate.of(2026, 3, 1));

        verify(lancamentoRepository).removerGeradosAPartirDe(c.getId(), LocalDate.of(2026, 3, 1), false);
        verify(lancamentoRepository, never()).removerNaoPagosAPartirDe(any(), any());
        verify(lancamentoRepository).removerNaoPagosForaDoPeriodo(c.getId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 1));
    }

    @Test
    void editarContaVariavelMantemOValorRealJaInformado() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null);
        com(c, "valorVariavel", true);

        service.editar(c.getId(), input(Login.ANA_ID, TipoConta.RECORRENTE, "2026-01", null, null, null, true, false), null);

        verify(lancamentoRepository).removerGeradosAPartirDe(c.getId(), LocalDate.of(2026, 11, 1), true);
    }

    @Test
    void contaQueDeixaDeSerVariavelRefazOsValoresInformados() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null);
        com(c, "valorVariavel", true);

        service.editar(c.getId(), input(Login.ANA_ID, TipoConta.RECORRENTE, "2026-01", null, null, null, false, false), null);

        verify(lancamentoRepository).removerGeradosAPartirDe(c.getId(), LocalDate.of(2026, 11, 1), false);
    }


    @Test
    void geraUmLancamentoPorMesComVencimentoNoUltimoDiaQuandoODiaNaoExiste() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        when(contaRepository.ativasNoPeriodo(Login.ANA_ID, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 1))).thenReturn(List.of(c));

        List<LancamentoResponse> r = service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 1));

        assertThat(r).extracting(LancamentoResponse::competencia).containsExactly("2025-01", "2025-02", "2025-03");
        assertThat(r).extracting(LancamentoResponse::vencimento).containsExactly(
                LocalDate.of(2025, 1, 31), LocalDate.of(2025, 2, 28), LocalDate.of(2025, 3, 31));
        assertThat(r).allSatisfy(l -> {
            assertThat(l.valor()).isEqualByComparingTo("100.00");
            assertThat(l.paga()).isFalse();
        });
    }

    @Test
    void lancamentoJaExistenteNaoEGeradoDeNovo() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        ContaLancamento existente = new ContaLancamento();
        com(existente, "conta", c);
        com(existente, "competencia", LocalDate.of(2025, 1, 1));
        com(existente, "vencimento", LocalDate.of(2025, 1, 31));
        com(existente, "valor", new BigDecimal("77.00"));
        when(contaRepository.ativasNoPeriodo(any(), any(), any())).thenReturn(List.of(c));
        gravados.add(existente);

        List<LancamentoResponse> r = service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 2, 1));

        assertThat(r).extracting(l -> l.valor().toPlainString()).containsExactly("77.00", "100.00");
    }

    @Test
    void lancamentosQueFaltamSaoInseridosNaOrdemDaContaEDoMes() {
        Conta primeira = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        Conta segunda = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        com(primeira, "id", new UUID(0, 1));
        com(segunda, "id", new UUID(0, 2));
        when(contaRepository.ativasNoPeriodo(any(), any(), any())).thenReturn(List.of(segunda, primeira));

        service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 2, 1));

        assertThat(gravados).extracting(l -> l.getConta().getId() + " " + l.getCompetencia()).containsExactly(
                primeira.getId() + " 2025-01-01", primeira.getId() + " 2025-02-01",
                segunda.getId() + " 2025-01-01", segunda.getId() + " 2025-02-01");
    }

    @Test
    void lancamentosQueJaExistemNaoSaoInseridosDeNovoNemRelidos() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        when(contaRepository.ativasNoPeriodo(any(), any(), any())).thenReturn(List.of(c));
        service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 2, 1));
        clearInvocations(lancamentoRepository);

        List<LancamentoResponse> r = service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 2, 1));

        assertThat(r).hasSize(2);
        verify(lancamentoRepository, never()).inserirSeNaoExistir(any(ContaLancamento.class));
        verify(lancamentoRepository, times(1)).doPeriodo(anyCollection(), any(), any());
    }

    @Test
    void parceladaNumeraAsParcelasEVariavelUsaOUltimoValorReal() {
        Conta parcelada = conta(ana, TipoConta.PARCELADA, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 1));
        com(parcelada, "parcelaInicial", 5);
        com(parcelada, "totalParcelas", 16);
        com(parcelada, "valorVariavel", true);
        when(lancamentoRepository.valoresReais(List.of(parcelada.getId()), LocalDate.of(2025, 3, 1))).thenReturn(List.of(
                new ValorReal(parcelada.getId(), LocalDate.of(2025, 1, 1), new BigDecimal("70.00")),
                new ValorReal(parcelada.getId(), LocalDate.of(2025, 2, 1), new BigDecimal("88.00"))));
        when(contaRepository.ativasNoPeriodo(any(), any(), any())).thenReturn(List.of(parcelada));

        LancamentoResponse l = service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 3, 1), LocalDate.of(2025, 3, 1)).get(0);

        assertThat(l.numeroParcela()).isEqualTo(7);
        assertThat(l.totalParcelas()).isEqualTo(16);
        assertThat(l.valor()).isEqualByComparingTo("88.00");
        assertThat(l.valorEstimado()).isTrue();
    }

    @Test
    void variavelBuscaOsValoresReaisUmaVezSoECadaMesUsaOUltimoAnteriorAEle() {
        Conta luz = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        com(luz, "valorVariavel", true);
        Conta aluguel = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        when(contaRepository.ativasNoPeriodo(any(), any(), any())).thenReturn(List.of(luz, aluguel));
        when(lancamentoRepository.valoresReais(List.of(luz.getId()), LocalDate.of(2025, 6, 1))).thenReturn(List.of(
                new ValorReal(luz.getId(), LocalDate.of(2024, 12, 1), new BigDecimal("90.00"))));

        List<LancamentoResponse> r = service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 4, 1), LocalDate.of(2025, 6, 1));

        assertThat(r).filteredOn(l -> l.contaId().equals(luz.getId())).extracting(LancamentoResponse::valor)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("90.00"), new BigDecimal("90.00"), new BigDecimal("90.00"));
        assertThat(r).filteredOn(l -> l.contaId().equals(aluguel.getId())).extracting(LancamentoResponse::valor)
                .usingElementComparator(BigDecimal::compareTo)
                .containsOnly(new BigDecimal("100.00"));
        verify(lancamentoRepository, times(1)).valoresReais(any(), any());
    }

    @Test
    void debitoAutomaticoVencidoFicaPago() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        com(c, "debitoAutomatico", true);
        when(contaRepository.ativasNoPeriodo(any(), any(), any())).thenReturn(List.of(c));

        LancamentoResponse l = service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1)).get(0);

        assertThat(l.paga()).isTrue();
        assertThat(l.dataPagamento()).isEqualTo(LocalDate.of(2025, 1, 31));
    }

    @Test
    void periodoDeConsultaEValidado() {
        assertThatThrownBy(() -> service.lancamentos(Login.ANA_ID, LocalDate.of(2025, 5, 1), LocalDate.of(2025, 4, 1)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.lancamentos(Login.ANA_ID, LocalDate.of(2020, 1, 1), LocalDate.of(2023, 1, 1)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void marcarComoPagoUsaHojeSemDataEValorRealAtualizaEstimativas() {
        Conta c = conta(ana, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        com(c, "valorVariavel", true);
        ContaLancamento l = new ContaLancamento();
        com(l, "id", UUID.randomUUID());
        com(l, "conta", c);
        com(l, "competencia", LocalDate.of(2025, 2, 1));
        com(l, "vencimento", LocalDate.of(2025, 2, 28));
        com(l, "valor", BigDecimal.TEN);
        com(l, "valorEstimado", true);
        when(lancamentoRepository.findById(l.getId())).thenReturn(Optional.of(l));

        LancamentoResponse r = service.atualizarLancamento(l.getId(), new LancamentoInput(true, new BigDecimal("55.00"), null));

        assertThat(r.paga()).isTrue();
        assertThat(r.dataPagamento()).isEqualTo(LocalDate.now(RELOGIO));
        assertThat(r.valor()).isEqualByComparingTo("55.00");
        assertThat(r.valorEstimado()).isFalse();
        assertThat(l.isBaixaManual()).isTrue();
        verify(lancamentoRepository).atualizarEstimativasDepoisDe(c.getId(), LocalDate.of(2025, 2, 1), new BigDecimal("55.00"));
    }

    @Test
    void naoAtualizaLancamentoDeOutraPessoa() {
        Conta c = conta(bruno, TipoConta.RECORRENTE, LocalDate.of(2025, 1, 1), null);
        ContaLancamento l = new ContaLancamento();
        com(l, "id", UUID.randomUUID());
        com(l, "conta", c);
        when(lancamentoRepository.findById(l.getId())).thenReturn(Optional.of(l));

        assertThatThrownBy(() -> service.atualizarLancamento(l.getId(), new LancamentoInput(true, null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(lancamentoRepository, never()).save(any());
    }

    private Conta financiamento() {
        Conta c = conta(ana, TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 1));
        com(c, "parcelaInicial", 1);
        com(c, "totalParcelas", 24);
        return c;
    }

    @Test
    void anteciparRegistraOPagamentoComoGastoPagoNoDia() {
        Conta parcelada = financiamento();

        ContaResponse r = service.antecipar(parcelada.getId(),
                new AntecipacaoInput(5, new BigDecimal("450.00"), LocalDate.of(2026, 11, 20)));

        assertThat(r.parcelasAntecipadas()).isEqualTo(5);
        assertThat(r.competenciaFim()).isEqualTo("2027-07");
        assertThat(r.parcelasRestantes()).isEqualTo(8);
        verify(lancamentoRepository).removerNaoPagosForaDoPeriodo(parcelada.getId(), LocalDate.of(2026, 1, 1), LocalDate.of(2027, 7, 1));
        var pago = org.mockito.ArgumentCaptor.forClass(ContaLancamento.class);
        verify(lancamentoRepository).save(pago.capture());
        assertThat(pago.getValue().isPaga()).isTrue();
        assertThat(pago.getValue().getValor()).isEqualByComparingTo("450.00");
        assertThat(pago.getValue().getDataPagamento()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(pago.getValue().getCompetencia()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(pago.getValue().getConta().getDescricao()).isEqualTo("Antecipação de 5 parcelas: CONTA");
        assertThat(pago.getValue().getConta().getPessoa()).isEqualTo(ana);
    }

    @Test
    void anteciparSemValorPagoNaoCriaGasto() {
        Conta parcelada = financiamento();

        service.antecipar(parcelada.getId(), new AntecipacaoInput(1, null, null));

        verify(lancamentoRepository, never()).save(any());
        assertThat(parcelada.getCompetenciaFim()).isEqualTo(LocalDate.of(2027, 11, 1));
    }

    @Test
    void naoAntecipaContaDeOutraPessoa() {
        Conta deBruno = conta(bruno, TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 1));

        assertThatThrownBy(() -> service.antecipar(deBruno.getId(), new AntecipacaoInput(1, null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void extratoLeOsLancamentosDaContaSemGerarNenhum() {
        Conta parcelada = financiamento();
        when(lancamentoRepository.findByContaIdOrderByCompetencia(parcelada.getId())).thenReturn(List.of());

        ExtratoDoFinanciamento extrato = service.extrato(parcelada.getId());

        assertThat(extrato.parcelas()).hasSize(24);
        assertThat(extrato.resumo().atrasadas()).isEqualTo(10);
        verify(lancamentoRepository, never()).inserirSeNaoExistir(any(ContaLancamento.class));
    }

    @Test
    void naoMostraOExtratoDeContaDeOutraPessoa() {
        Conta deBruno = conta(bruno, TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 1));

        assertThatThrownBy(() -> service.extrato(deBruno.getId())).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}

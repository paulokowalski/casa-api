package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RelogioConfig;
import java.time.Clock;
import java.time.Instant;

import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.categoria.Categorias;
import com.kowalski.casaapi.categoria.CategoriaService;

import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CompraServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);

    private final CompraRepository compraRepository = mock(CompraRepository.class);
    private final TipoLancamentoRepository tipoRepository = mock(TipoLancamentoRepository.class);
    private final CategoriaService categoriaService = mock(CategoriaService.class);
    private final CompraParcelaRepository parcelaRepository = mock(CompraParcelaRepository.class);
    private final PessoaService pessoaService = mock(PessoaService.class);
    private final CompraService service = new CompraService(
            compraRepository, tipoRepository, categoriaService, parcelaRepository, pessoaService, new UsuarioLogado(), RELOGIO);

    private final UUID tipoId = UUID.randomUUID();
    private final UUID categoriaId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(tipoRepository.findById(tipoId)).thenReturn(Optional.of(TipoLancamento.builder().id(tipoId).nome("NUBANK").build()));
        when(categoriaService.buscar(categoriaId)).thenReturn(Categorias.builder().id(categoriaId).nome("MERCADO").build());
        when(pessoaService.buscarPorNome(anyString())).thenAnswer(i -> pessoaDe(i.getArgument(0)));
        when(pessoaService.porId(any())).thenAnswer(i -> Optional.of(Login.pessoa(i.getArgument(0), "QUEM-CADASTROU")));
    }

    @AfterEach
    void tearDown() {
        Login.sair();
    }

    private static Pessoa pessoaDe(String nome) {
        return switch (nome.trim().toUpperCase()) {
            case "ANA" -> Login.pessoa(Login.ANA_ID, "ANA");
            case "BRUNO" -> Login.pessoa(Login.BRUNO_ID, "BRUNO");
            default -> throw new RegraDeNegocioException("Não existe pessoa cadastrada com o nome " + nome.trim());
        };
    }

    private CompraInput input(String pessoas, String valor, int parcelas) {
        return new CompraInput("geladeira", new BigDecimal(valor), LocalDate.of(2026, 1, 15), parcelas,
                pessoas, tipoId, categoriaId, null);
    }

    private List<Compra> salvas(int vezes) {
        ArgumentCaptor<Compra> captor = ArgumentCaptor.forClass(Compra.class);
        verify(compraRepository, times(vezes)).save(captor.capture());
        return captor.getAllValues();
    }

    @Test
    void salvarCriaParcelasAPartirDoMesSeguinte() {
        Login.comoAna();
        service.salvar(input("Ana", "100.00", 3));

        Compra compra = salvas(1).get(0);
        assertThat(compra.getNomeProduto()).isEqualTo("GELADEIRA");
        assertThat(compra.nomeDaPessoa()).isEqualTo("ANA");
        assertThat(compra.nomeDoCartao()).isEqualTo("NUBANK");
        assertThat(compra.getValorProduto()).isEqualByComparingTo("100.00");
        assertThat(compra.getParcelas()).extracting(CompraParcela::getNumeroParcela).containsExactly(1, 2, 3);
        assertThat(compra.getParcelas()).extracting(CompraParcela::getDataParcela).containsExactly(
                LocalDate.of(2026, 2, 15), LocalDate.of(2026, 3, 15), LocalDate.of(2026, 4, 15));
        assertThat(compra.getParcelas()).extracting(CompraParcela::getValorParcela)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33"));
    }

    @Test
    void compraDivididaViraUmaCompraPorPessoaComValorRateado() {
        Login.comoAna();
        service.salvar(input("Ana, Bruno ,", "100.00", 2));

        List<Compra> compras = salvas(2);
        assertThat(compras).extracting(Compra::nomeDaPessoa).containsExactly("ANA", "BRUNO");
        assertThat(compras).allSatisfy(c -> {
            assertThat(c.getValorProduto()).isEqualByComparingTo("50.00");
            assertThat(c.getParcelas()).hasSize(2)
                    .allSatisfy(p -> assertThat(p.getValorParcela()).isEqualByComparingTo("25.00"));
        });
    }

    @Test
    void usuarioNaoCadastraCompraSoDeOutraPessoa() {
        Login.comoAna();
        assertThatThrownBy(() -> service.salvar(input("Bruno", "100.00", 1)))
                .isInstanceOf(AccessDeniedException.class);
        verify(compraRepository, never()).save(any());
    }

    @Test
    void mesmaPessoaRepetidaNaDivisaoNaoESalva() {
        Login.comoAna();
        assertThatThrownBy(() -> service.salvar(input("Ana, Bruno, bruno", "100.00", 1)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A mesma pessoa aparece mais de uma vez na compra");
        verify(compraRepository, never()).save(any());
    }

    @Test
    void adminCadastraCompraDeOutraPessoa() {
        Login.comoAdmin();
        service.salvar(input("Bruno", "100.00", 1));

        assertThat(salvas(1)).extracting(Compra::nomeDaPessoa).containsExactly("BRUNO");
    }

    @Test
    void rateioDeixaOsCentavosQueSobramComAPrimeiraPessoa() {
        assertThat(input("A,B,C", "100.00", 1).dividirEntrePessoas()).extracting(CompraInput::valorProduto)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33"));
        assertThat(input("A,B", "0.05", 1).dividirEntrePessoas()).extracting(CompraInput::valorProduto)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("0.03"), new BigDecimal("0.02"));
    }

    @Test
    void compraParaNomeSemPessoaCadastradaNaoESalva() {
        Login.comoAdmin();
        assertThatThrownBy(() -> service.salvar(input("Ana, Zeca", "100.00", 1)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não existe pessoa cadastrada com o nome Zeca");
        verify(compraRepository, never()).save(any());
    }

    @Test
    void salvarSemNenhumaPessoaNaListaNaoGrava() {
        Login.comoAna();
        assertThatThrownBy(() -> service.salvar(input(" , ", "10", 1)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome da pessoa é obrigatório");
        verify(compraRepository, never()).save(any());
    }

    private Compra compraDe(String pessoa) {
        Compra c = Compra.builder().id(UUID.randomUUID()).pessoa(pessoaDe(pessoa)).numeroParcelas(1)
                .parcelas(new ArrayList<>()).build();
        when(compraRepository.buscarParaAlterar(c.getId())).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void editarRecriaAsParcelas() {
        Login.comoAna();
        Compra c = compraDe("ANA");

        service.editar(c.getId(), input("Ana", "90.00", 3));

        verify(parcelaRepository).apagarParcelasDaCompra(c.getId());
        assertThat(c.getParcelas()).hasSize(3);
        assertThat(c.getValorProduto()).isEqualByComparingTo("90.00");
        verify(compraRepository).save(c);
    }

    @Test
    void editarComMaisDeUmaPessoaERecusadoComMensagemClara() {
        Login.comoAdmin();
        Compra c = compraDe("ANA");

        assertThatThrownBy(() -> service.editar(c.getId(), input("Ana, Bruno", "10", 1)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Na edição a compra é de uma pessoa só");
        verify(compraRepository, never()).buscarParaAlterar(any());
        verify(compraRepository, never()).save(any());
    }

    @Test
    void editarERemoverBuscamACompraTravadaParaAlterar() {
        Login.comoAna();
        Compra c = compraDe("ANA");

        service.editar(c.getId(), input("Ana", "10", 1));
        service.remover(c.getId());

        verify(compraRepository, times(2)).buscarParaAlterar(c.getId());
        verify(compraRepository, never()).findById(any());
    }

    @Test
    void naoEditaCompraDeOutraPessoa() {
        Login.comoAna();
        Compra c = compraDe("BRUNO");

        assertThatThrownBy(() -> service.editar(c.getId(), input("Bruno", "10", 1)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(compraRepository, never()).save(any());
    }

    @Test
    void naoPassaACompraParaOutraPessoa() {
        Login.comoAna();
        Compra c = compraDe("ANA");

        assertThatThrownBy(() -> service.editar(c.getId(), input("Bruno", "10", 1)))
                .isInstanceOf(AccessDeniedException.class);
        verify(compraRepository, never()).save(any());
    }

    @Test
    void adminEditaCompraDeQualquerPessoa() {
        Login.comoAdmin();
        Compra c = compraDe("BRUNO");

        service.editar(c.getId(), input("Ana", "10", 1));

        assertThat(c.nomeDaPessoa()).isEqualTo("ANA");
    }

    @Test
    void removerApagaSoAPropriaCompra() {
        Login.comoAna();
        Compra minha = compraDe("ana");
        Compra outra = compraDe("BRUNO");

        service.remover(minha.getId());
        verify(compraRepository).delete(minha);

        assertThatThrownBy(() -> service.remover(outra.getId())).isInstanceOf(RecursoNaoEncontradoException.class);
        verify(compraRepository, never()).delete(outra);
    }

    private Compra parteDaDivisao(String pessoa, long cadastradaPor, UUID divisaoId) {
        Compra c = compraDe(pessoa);
        com(c, "cadastradaPor", Login.pessoa(cadastradaPor, "QUEM-CADASTROU"));
        com(c, "divisaoId", divisaoId);
        return c;
    }

    @Test
    void compraDivididaGuardaQuemCadastrouEADivisao() {
        Login.comoAna();
        service.salvar(input("Ana, Bruno", "100.00", 1));

        List<Compra> compras = salvas(2);
        assertThat(compras).allSatisfy(c -> assertThat(c.foiCadastradaPor(Login.ANA_ID)).isTrue());
        assertThat(compras.get(0).getDivisaoId()).isNotNull().isEqualTo(compras.get(1).getDivisaoId());
    }

    @Test
    void compraDeUmaPessoaSoNaoTemDivisao() {
        Login.comoAna();
        service.salvar(input("Ana", "100.00", 1));

        assertThat(salvas(1).get(0).getDivisaoId()).isNull();
    }

    @Test
    void quemCadastrouApagaADivisaoInteira() {
        Login.comoAna();
        UUID divisao = UUID.randomUUID();
        Compra daAna = parteDaDivisao("ANA", Login.ANA_ID, divisao);
        Compra doBruno = parteDaDivisao("BRUNO", Login.ANA_ID, divisao);
        when(compraRepository.findByDivisaoId(divisao)).thenReturn(List.of(daAna, doBruno));

        service.remover(daAna.getId());

        verify(compraRepository).deleteAll(List.of(daAna, doBruno));
    }

    @Test
    void quemCadastrouEditaAParteDeOutraPessoa() {
        Login.comoAna();
        Compra doBruno = parteDaDivisao("BRUNO", Login.ANA_ID, UUID.randomUUID());

        service.editar(doBruno.getId(), input("Bruno", "40.00", 1));

        assertThat(doBruno.getValorProduto()).isEqualByComparingTo("40.00");
    }

    @Test
    void quemCadastrouNaoPassaAParteParaOutraPessoa() {
        Login.comoAna();
        Compra minha = parteDaDivisao("ANA", Login.ANA_ID, null);
        Compra doBruno = parteDaDivisao("BRUNO", Login.ANA_ID, UUID.randomUUID());

        assertThatThrownBy(() -> service.editar(minha.getId(), input("Bruno", "10", 1)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.editar(doBruno.getId(), input("Carla", "10", 1)))
                .isInstanceOf(AccessDeniedException.class);
        verify(compraRepository, never()).save(any());
    }

    @Test
    void quemRecebeuAParteApagaSoAParteDela() {
        Login.como(Login.BRUNO_ID, "BRUNO", Papel.USUARIO);
        Compra doBruno = parteDaDivisao("BRUNO", Login.ANA_ID, UUID.randomUUID());

        service.remover(doBruno.getId());

        verify(compraRepository).delete(doBruno);
        verify(compraRepository, never()).findByDivisaoId(any());
    }

    @Test
    void removerCompraInexistenteDa404() {
        Login.comoAdmin();
        assertThatThrownBy(() -> service.remover(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void adminListaTodasAsCompras() {
        Login.comoAdmin();
        List<CompraRegistroResponse> todas = List.of(registro("ANA"));
        when(compraRepository.listarRegistros()).thenReturn(todas);

        assertThat(service.buscarTodos(null, null)).isSameAs(todas);
        assertThat(service.buscarTodos("", "TODOS")).isSameAs(todas);
    }

    @Test
    void adminFiltraPorPessoaECartaoNoBanco() {
        Login.comoAdmin();
        service.buscarTodos("ANA", null);
        verify(compraRepository).listarRegistrosDaPessoa("ANA");
        service.buscarTodos(null, "NUBANK");
        verify(compraRepository).listarRegistrosDoCartao("NUBANK");
        service.buscarTodos("ANA", "NUBANK");
        verify(compraRepository).listarRegistrosDaPessoaECartao("ANA", "NUBANK");
    }

    @Test
    void usuarioListaSoAsPropriasCompras() {
        Login.comoAna();
        List<CompraRegistroResponse> minhas = List.of(registro("ANA"));
        when(compraRepository.listarRegistrosDaPessoa("ANA")).thenReturn(minhas);

        assertThat(service.buscarTodos(null, null)).isSameAs(minhas);
        verify(compraRepository, never()).listarRegistros();
    }

    @Test
    void usuarioNaoListaComprasDeOutraPessoa() {
        Login.comoAna();
        assertThatThrownBy(() -> service.buscarTodos("BETO", null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void parcelasDoMesFiltramPorPeriodoECartaoSoQuandoInformado() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(List.of());
        when(parcelaRepository.buscarPorPeriodoECartao(any(), any(), any(), any())).thenReturn(List.of());

        service.buscarPorMesENome("2026", "11", "ANA", "TODOS", "TODOS");
        verify(parcelaRepository).buscarPorPeriodo(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), "ANA");

        service.buscarPorMesENome("2026", "12", "ANA", "NUBANK", "TODOS");
        verify(parcelaRepository).buscarPorPeriodoECartao(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1), "ANA", "NUBANK");
    }

    @Test
    void mesSemZeroAEsquerdaEquivaleAoComZero() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(List.of());
        service.buscarPorMesENome("2026", "7", "ANA", "TODOS", "TODOS");
        service.buscarPorMesENome("2026", "07", "ANA", "TODOS", "TODOS");
        verify(parcelaRepository, times(2)).buscarPorPeriodo(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 8, 1), "ANA");
    }

    @Test
    void mesInvalidoDaErroDeValidacao() {
        assertThatThrownBy(() -> service.buscarPorMesENome("2026", "13", "ANA", "TODOS", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.buscarPorMesENome("2026", "xx", "ANA", "TODOS", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void periodoBuscaDoPrimeiroDiaDeDeAteOMesSeguinteDeAte() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(List.of());
        when(parcelaRepository.buscarPorPeriodoECartao(any(), any(), any(), any())).thenReturn(List.of());

        service.buscarPorPeriodo("2026-08", "2027-11", "ANA", "TODOS");
        verify(parcelaRepository).buscarPorPeriodo(LocalDate.of(2026, 8, 1), LocalDate.of(2027, 12, 1), "ANA");

        service.buscarPorPeriodo("2026-08", "2026-08", "ANA", "NUBANK");
        verify(parcelaRepository).buscarPorPeriodoECartao(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 9, 1), "ANA", "NUBANK");
    }

    @Test
    void periodoInvertidoOuLongoDemaisERecusado() {
        assertThatThrownBy(() -> service.buscarPorPeriodo("2026-08", "2026-07", "ANA", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.buscarPorPeriodo("2026-01", "2029-01", "ANA", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.buscarPorPeriodo("2026/01", "2026-02", "ANA", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void salvarGravaADataDeCadastroNoFusoDaCasa() {
        Login.comoAna();
        service.salvar(input("Ana", "100.00", 1));

        assertThat(salvas(1).get(0).getDataCadastro()).isEqualTo(LocalDateTime.of(2026, 11, 23, 12, 0));
    }

    @Test
    void usuarioCadastraDivisaoEmQueNaoEOPrimeiroEOsCentavosFicamComOPrimeiro() {
        Login.comoAna();
        service.salvar(input("Bruno, Ana", "0.05", 1));

        List<Compra> compras = salvas(2);
        assertThat(compras).extracting(Compra::nomeDaPessoa).containsExactly("BRUNO", "ANA");
        assertThat(compras).extracting(Compra::getValorProduto)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("0.03"), new BigDecimal("0.02"));
    }

    @Test
    void cartaoInexistenteNaoSalvaNada() {
        Login.comoAna();
        UUID outroCartao = UUID.randomUUID();
        when(tipoRepository.findById(outroCartao)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.salvar(new CompraInput("geladeira", BigDecimal.TEN, LocalDate.of(2026, 1, 15), 1,
                "Ana", outroCartao, categoriaId, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(compraRepository, never()).save(any());
    }

    @Test
    void loginSemPessoaCadastradaNaoSalva() {
        Login.comoAna();
        when(pessoaService.porId(Login.ANA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.salvar(input("Ana", "100.00", 1)))
                .isInstanceOf(AccessDeniedException.class);
        verify(compraRepository, never()).save(any());
    }

    @Test
    void editarCompraInexistenteDa404() {
        Login.comoAdmin();
        assertThatThrownBy(() -> service.editar(UUID.randomUUID(), input("Ana", "10", 1)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(compraRepository, never()).save(any());
    }

    @Test
    void editarMantemQuemCadastrouEADivisao() {
        Login.comoAna();
        UUID divisao = UUID.randomUUID();
        Compra doBruno = parteDaDivisao("BRUNO", Login.ANA_ID, divisao);

        service.editar(doBruno.getId(), input(" bruno ", "40.00", 2));

        assertThat(doBruno.getDivisaoId()).isEqualTo(divisao);
        assertThat(doBruno.foiCadastradaPor(Login.ANA_ID)).isTrue();
        assertThat(doBruno.nomeDaPessoa()).isEqualTo("BRUNO");
    }

    @Test
    void removerSemIdERecusado() {
        Login.comoAna();
        assertThatThrownBy(() -> service.remover(null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O ID da compra é obrigatório");
    }

    @Test
    void adminRemoveParteDeDivisaoQueNaoCadastrouApagaSoEla() {
        Login.comoAdmin();
        Compra doBruno = parteDaDivisao("BRUNO", Login.ANA_ID, UUID.randomUUID());

        service.remover(doBruno.getId());

        verify(compraRepository).delete(doBruno);
        verify(compraRepository, never()).deleteAll(any());
    }

    @Test
    void usuarioFiltraPorCartaoSoNasPropriasCompras() {
        Login.comoAna();
        service.buscarTodos(null, " nubank ");

        verify(compraRepository).listarRegistrosDaPessoaECartao("ANA", "nubank");
    }

    @Test
    void cartaoTodosEmMinusculasNaoFiltra() {
        Login.comoAdmin();
        service.buscarTodos(null, " todos ");

        verify(compraRepository).listarRegistros();
    }

    @Test
    void parcelasDoMesExigemAnoMesPessoaECartao() {
        assertThatThrownBy(() -> service.buscarPorMesENome(" ", "11", "ANA", "TODOS", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O ano é obrigatório");
        assertThatThrownBy(() -> service.buscarPorMesENome("2026", null, "ANA", "TODOS", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O mês é obrigatório");
        assertThatThrownBy(() -> service.buscarPorMesENome("2026", "11", "", "TODOS", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A pessoa é obrigatória");
        assertThatThrownBy(() -> service.buscarPorMesENome("2026", "11", "ANA", null, "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cartão é obrigatório");
        verifyNoInteractions(parcelaRepository);
    }

    @Test
    void parcelasDoMesComCartaoTodosEmMinusculasNaoFiltramPorCartao() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(List.of());

        service.buscarPorMesENome("2026", "11", "ANA", "todos", "TODOS");

        verify(parcelaRepository).buscarPorPeriodo(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), "ANA");
        verify(parcelaRepository, never()).buscarPorPeriodoECartao(any(), any(), any(), any());
    }

    private List<CompraParcela> parcelasDeUmaCompraEm3Vezes() {
        Compra compra = Compra.nova(new DadosDaCompra("tv", new BigDecimal("300.00"), LocalDate.of(2026, 8, 10), 3,
                pessoaDe("ANA"), TipoLancamento.builder().id(tipoId).nome("NUBANK").build(), null, null), LocalDateTime.now(RELOGIO), null, null);
        com(compra, "id", UUID.randomUUID());
        return compra.getParcelas();
    }

    @Test
    void parcelasDoMesFiltramSoAsUltimasParcelas() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(parcelasDeUmaCompraEm3Vezes());

        CompraResponse r = service.buscarPorMesENome("2026", "11", "ANA", "TODOS", "SIM");

        assertThat(r.compras()).singleElement().satisfies(p -> assertThat(p.numeroParcela()).isEqualTo(3));
    }

    @Test
    void periodoNaoFiltraUltimaParcela() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(parcelasDeUmaCompraEm3Vezes());

        CompraResponse r = service.buscarPorPeriodo("2026-09", "2026-11", "ANA", "TODOS");

        assertThat(r.compras()).extracting(CompraParcelaResponse::numeroParcela).containsExactly(1, 2, 3);
    }

    @Test
    void periodoDe36MesesContandoOsDoisExtremosEAceito() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(List.of());

        service.buscarPorPeriodo("2026-01", "2028-12", "ANA", "TODOS");

        verify(parcelaRepository).buscarPorPeriodo(LocalDate.of(2026, 1, 1), LocalDate.of(2029, 1, 1), "ANA");
    }

    @Test
    void periodoDe37MesesERecusado() {
        assertThatThrownBy(() -> service.buscarPorPeriodo("2026-01", "2029-01", "ANA", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O período pode ter no máximo 36 meses");
        verifyNoInteractions(parcelaRepository);
    }

    @Test
    void periodoExigePessoa() {
        assertThatThrownBy(() -> service.buscarPorPeriodo("2026-01", "2026-02", " ", "TODOS"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A pessoa é obrigatória");
    }

    @Test
    void periodoSemCartaoNaoFiltraPorCartao() {
        when(parcelaRepository.buscarPorPeriodo(any(), any(), any())).thenReturn(List.of());

        service.buscarPorPeriodo("2026-01", "2026-01", "ANA", null);

        verify(parcelaRepository).buscarPorPeriodo(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1), "ANA");
    }

    @Test
    void totaisDosCartoesVaoDoPrimeiroDiaAoFimDoUltimoMes() {
        var dezembro = new TotalDoCartaoNoMes(2026, 12, tipoId, "NUBANK", 10, new BigDecimal("150.00"));
        var janeiro = new TotalDoCartaoNoMes(2027, 1, tipoId, "NUBANK", null, new BigDecimal("80.00"));
        when(parcelaRepository.totaisPorCartaoEMes(Login.ANA_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 1)))
                .thenReturn(List.of(dezembro, janeiro));

        assertThat(service.totaisDosCartoes(Login.ANA_ID, YearMonth.of(2026, 12), YearMonth.of(2027, 1)))
                .containsExactly(dezembro, janeiro);
    }

    @Test
    void temParcelaNoCartaoOlhaSoOMesPedido() {
        when(parcelaRepository.temParcelaNoCartao(Login.ANA_ID, tipoId, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)))
                .thenReturn(true);

        assertThat(service.temParcelaNoCartao(Login.ANA_ID, tipoId, YearMonth.of(2026, 12))).isTrue();
        assertThat(service.temParcelaNoCartao(Login.ANA_ID, tipoId, YearMonth.of(2026, 11))).isFalse();
    }

    private static CompraRegistroResponse registro(String pessoa) {
        return new CompraRegistroResponse(UUID.randomUUID(), "TV", BigDecimal.TEN, LocalDate.now(RELOGIO), YearMonth.of(2026, 12), 1, pessoa, "NUBANK", LocalDateTime.now(RELOGIO), null);
    }

    private CompraInput inputEmDezembro(String nome, YearMonth fatura) {
        return new CompraInput(nome, new BigDecimal("100.00"), LocalDate.of(2026, 12, 27), 1, "Ana", tipoId, categoriaId, fatura);
    }

    private void cartaoFechaEm(Integer fechamento, Integer vencimento) {
        when(tipoRepository.findById(tipoId)).thenReturn(Optional.of(
                TipoLancamento.builder().id(tipoId).nome("NUBANK").diaFechamento(fechamento).diaVencimento(vencimento).build()));
    }

    @Test
    void compraNovaSemFaturaUsaOFechamentoDoCartao() {
        Login.comoAna();
        cartaoFechaEm(25, 5);

        service.salvar(inputEmDezembro("tv", null));

        assertThat(salvas(1).getFirst().getPrimeiraFatura()).isEqualTo(YearMonth.of(2027, 2));
    }

    @Test
    void compraNovaComFaturaEscolhidaRespeitaAEscolha() {
        Login.comoAna();
        cartaoFechaEm(25, 5);

        service.salvar(inputEmDezembro("tv", YearMonth.of(2027, 1)));

        assertThat(salvas(1).getFirst().getPrimeiraFatura()).isEqualTo(YearMonth.of(2027, 1));
    }

    @Test
    void editarSoONomeSemEnviarAFaturaNaoMudaACompraDeMes() {
        Login.comoAna();
        service.salvar(inputEmDezembro("tv", null));
        Compra compra = salvas(1).getFirst();
        UUID id = UUID.randomUUID();
        when(compraRepository.buscarParaAlterar(id)).thenReturn(Optional.of(compra));
        cartaoFechaEm(25, 5);

        service.editar(id, inputEmDezembro("televisão", null));

        assertThat(compra.getNomeProduto()).isEqualTo("TELEVISÃO");
        assertThat(compra.getParcelas()).extracting(CompraParcela::getDataParcela).containsExactly(LocalDate.of(2027, 1, 27));
    }
}

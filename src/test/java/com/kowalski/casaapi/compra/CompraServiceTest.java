package com.kowalski.casaapi.compra;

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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
            default -> throw new IllegalArgumentException("Não existe pessoa cadastrada com o nome " + nome.trim());
        };
    }

    private CompraInput input(String pessoas, String valor, int parcelas) {
        return new CompraInput("geladeira", new BigDecimal(valor), LocalDate.of(2026, 1, 15), parcelas,
                pessoas, tipoId, categoriaId);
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
        assertThat(compra.getParcelas()).allSatisfy(p -> assertThat(p.getValorParcela()).isEqualByComparingTo("33.33"));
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
                .isInstanceOf(IllegalArgumentException.class)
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
    void rateioArredondaMetadeParaCima() {
        assertThat(input("A,B,C", "100.00", 1).dividirEntrePessoas())
                .allSatisfy(i -> assertThat(i.valorProduto()).isEqualByComparingTo("33.33"));
        assertThat(input("A,B", "0.05", 1).dividirEntrePessoas())
                .allSatisfy(i -> assertThat(i.valorProduto()).isEqualByComparingTo("0.03"));
    }

    @Test
    void compraParaNomeSemPessoaCadastradaNaoESalva() {
        Login.comoAdmin();
        assertThatThrownBy(() -> service.salvar(input("Ana, Zeca", "100.00", 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Não existe pessoa cadastrada com o nome Zeca");
        verify(compraRepository, never()).save(any());
    }

    @Test
    void salvarValidaOsCamposObrigatorios() {
        Login.comoAna();
        assertThatThrownBy(() -> service.salvar(input("Ana", "10", 0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.salvar(input(" ", "10", 1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.salvar(new CompraInput(" ", BigDecimal.TEN, LocalDate.now(RELOGIO), 1, "Ana", tipoId, categoriaId)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.salvar(new CompraInput("geladeira", BigDecimal.TEN, LocalDate.now(RELOGIO), 1, "Ana", tipoId, null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("categoria");
        verify(compraRepository, never()).save(any());
    }

    private Compra compraDe(String pessoa) {
        Compra c = Compra.builder().id(UUID.randomUUID()).pessoa(pessoaDe(pessoa)).numeroParcelas(1)
                .parcelas(new ArrayList<>()).build();
        when(compraRepository.findById(c.getId())).thenReturn(Optional.of(c));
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
        c.setCadastradaPor(Login.pessoa(cadastradaPor, "QUEM-CADASTROU"));
        c.setDivisaoId(divisaoId);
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
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.buscarPorMesENome("2026", "xx", "ANA", "TODOS", "TODOS"))
                .isInstanceOf(IllegalArgumentException.class);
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
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.buscarPorPeriodo("2026-01", "2029-01", "ANA", "TODOS"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.buscarPorPeriodo("2026/01", "2026-02", "ANA", "TODOS"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static CompraRegistroResponse registro(String pessoa) {
        return new CompraRegistroResponse(UUID.randomUUID(), "TV", BigDecimal.TEN, LocalDate.now(RELOGIO), 1, pessoa, "NUBANK", LocalDateTime.now(RELOGIO), null);
    }
}

package com.kowalski.casaapi.api.v1.controller;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.pihole.FormaDominio;
import com.kowalski.casaapi.pihole.TipoDominio;
import com.kowalski.casaapi.pihole.EstadoBloqueio;
import com.kowalski.casaapi.auth.*;
import com.kowalski.casaapi.auth.AuthService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.categoria.CategoriaDtos.CategoriaResponse;
import com.kowalski.casaapi.categoria.GrupoDeOrcamento;
import com.kowalski.casaapi.compra.*;
import com.kowalski.casaapi.conta.*;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.fatura.*;
import com.kowalski.casaapi.geracao.*;
import com.kowalski.casaapi.internet.*;
import com.kowalski.casaapi.passagens.*;
import com.kowalski.casaapi.precos.PrecosDtos.PalavraDoAnuncio;
import com.kowalski.casaapi.precos.PrecosDtos.PrecosApagados;
import com.kowalski.casaapi.precos.CompraDeProduto;
import com.kowalski.casaapi.precos.ComprasDeProdutoService;
import com.kowalski.casaapi.precos.PrecosService;
import com.kowalski.casaapi.renda.*;
import com.kowalski.casaapi.ventilacao.*;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoService;
import com.kowalski.casaapi.arcondicionado.Esforco;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.servidor.*;
import com.kowalski.casaapi.pessoa.PessoaResponse;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.despesa.*;
import com.kowalski.casaapi.filtro.*;
import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@AutoConfigureMockMvc(addFilters = false)
@Import({UsuarioLogado.class, com.kowalski.casaapi.comum.RelogioConfig.class, com.kowalski.casaapi.crescimento.comum.CrescimentoConfig.class})
class ContratoEndpointsTest {

    private static final String CONTA_VALIDA = """
            {"pessoaId":1,"descricao":"Internet","tipo":"RECORRENTE","valor":129.90,"diaVencimento":10,"competenciaInicio":"2026-01"}""";

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    @Autowired MockMvc mvc;

    @MockitoBean CompraService compraService;
    @MockitoBean DespesaService despesaService;
    @MockitoBean FiltroService filtroService;
    @MockitoBean com.kowalski.casaapi.categoria.CategoriaService categoriaService;
    @MockitoBean FaturaService faturaService;
    @MockitoBean RendaService rendaService;
    @MockitoBean GeracaoService geracaoService;
    @MockitoBean com.kowalski.casaapi.geracao.TarifaEnergiaService tarifaEnergiaService;
    @MockitoBean com.kowalski.casaapi.geracao.RetornoDoSolarService retornoDoSolarService;
    @MockitoBean PessoaService pessoaService;
    @MockitoBean ContaService contaService;
    @MockitoBean AuthService authService;
    @MockitoBean ServidorService servidorService;
    @MockitoBean com.kowalski.casaapi.servidor.ProcessosService processosService;
    @MockitoBean InternetService internetService;
    @MockitoBean VentilacaoService ventilacaoService;
    @MockitoBean ArCondicionadoService arCondicionadoService;
    @MockitoBean com.kowalski.casaapi.arcondicionado.ControleDoAr controleDoAr;
    @MockitoBean com.kowalski.casaapi.arcondicionado.ProgramacaoDoAr programacaoDoAr;
    @MockitoBean com.kowalski.casaapi.pihole.PiholeService piholeService;
    @MockitoBean PassagensService passagensService;
    @MockitoBean RotasPassagemService rotasPassagemService;
    @MockitoBean ComprasDePassagemService comprasDePassagemService;
    @MockitoBean PrecosService precosService;
    @MockitoBean ComprasDeProdutoService comprasDeProdutoService;
    @MockitoBean com.kowalski.casaapi.veiculo.VeiculoService veiculoService;
    @MockitoBean com.kowalski.casaapi.veiculo.CuidadoService cuidadoService;
    @MockitoBean com.kowalski.casaapi.crescimento.familia.FamiliaService familiaService;
    @MockitoBean com.kowalski.casaapi.crescimento.crianca.CriancaService criancaService;
    @MockitoBean com.kowalski.casaapi.crescimento.medida.MedicaoService medicaoService;
    @MockitoBean com.kowalski.casaapi.crescimento.foto.FotoService fotoService;
    @MockitoBean com.kowalski.casaapi.crescimento.exame.ExameService exameService;
    @MockitoBean com.kowalski.casaapi.crescimento.diario.RegistroService registroService;
    @MockitoBean com.kowalski.casaapi.crescimento.album.AlbumService albumService;
    @MockitoBean com.kowalski.casaapi.crescimento.consulta.ConsultaService consultaService;
    @MockitoBean com.kowalski.casaapi.crescimento.consulta.PerguntaService perguntaService;
    @MockitoBean com.kowalski.casaapi.crescimento.marco.MarcoService marcoService;
    @MockitoBean com.kowalski.casaapi.crescimento.vacina.VacinaService vacinaService;
    @MockitoBean com.kowalski.casaapi.crescimento.agenda.AgendaService agendaService;
    @MockitoBean com.kowalski.casaapi.agenda.MinhaAgendaService minhaAgendaService;
    @MockitoBean com.kowalski.casaapi.agenda.ConexaoGoogle conexaoGoogle;
    @MockitoBean com.kowalski.casaapi.compra.CartaoService cartaoService;
    @MockitoBean com.kowalski.casaapi.errotela.ErroDaTelaService erroDaTelaService;
    @MockitoBean com.kowalski.casaapi.orcamento.OrcamentoCartaoService orcamentoCartaoService;

    @BeforeEach
    void ana() {
        Login.comoAna();
    }

    @AfterEach
    void sair() {
        Login.sair();
    }

    private static final String COMPRA = """
            {"nomeProduto":"tv","valorProduto":100,"dataCompra":"2026-01-10","numeroParcelas":2,
             "nomePessoaCompra":"ANA","tipoLancamentoId":"%s","categoriaId":"%s"}
            """.formatted(UUID.randomUUID(), UUID.randomUUID());

    @Nested
    class Compras {

        @Test
        void listar() throws Exception {
            mvc.perform(get("/v1/compras")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
            verify(compraService).buscarTodos(null, null);
        }

        @Test
        void listarComFiltros() throws Exception {
            mvc.perform(get("/v1/compras").param("pessoa", "ANA").param("cartao", "NUBANK")).andExpect(status().isOk());
            verify(compraService).buscarTodos("ANA", "NUBANK");
        }

        @Test
        void parcelasDoPeriodoUsaTODOSComoPadrao() throws Exception {
            when(compraService.buscarPorPeriodo(any(), any(), any(), any()))
                    .thenReturn(new CompraResponse(List.of()));

            mvc.perform(get("/v1/compras/parcelas").param("de", "2026-08").param("ate", "2027-11").param("pessoa", "ANA"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.compras").isArray());
            verify(compraService).buscarPorPeriodo("2026-08", "2027-11", "ANA", "TODOS");
        }

        @Test
        void parcelasDoPeriodoSemDeDa400() throws Exception {
            mvc.perform(get("/v1/compras/parcelas").param("ate", "2027-11").param("pessoa", "ANA"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void parcelasDoMesUsaTODOSComoPadrao() throws Exception {
            when(compraService.buscarPorMesENome(any(), any(), any(), any(), any()))
                    .thenReturn(new CompraResponse(List.of()));

            mvc.perform(get("/v1/compras/parcelas/2026/11").param("pessoa", "ANA"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.compras").isArray());
            verify(compraService).buscarPorMesENome("2026", "11", "ANA", "TODOS", "TODOS");
        }

        @Test
        void parcelasDoMesComCartaoEUltimaParcela() throws Exception {
            mvc.perform(get("/v1/compras/parcelas/2026/01")
                    .param("pessoa", "ANA").param("cartao", "NUBANK").param("ultimaParcela", "SIM"));
            verify(compraService).buscarPorMesENome("2026", "01", "ANA", "NUBANK", "SIM");
        }

        @Test
        void parcelasSemPessoaDa400ComMensagem() throws Exception {
            mvc.perform(get("/v1/compras/parcelas/2026/11"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O parâmetro pessoa é obrigatório"));
        }

        @Test
        void parcelasDeOutraPessoaDa403() throws Exception {
            mvc.perform(get("/v1/compras/parcelas/2026/11").param("pessoa", "BRUNO"))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(compraService);
        }

        @Test
        void parcelasDoPeriodoDeOutraPessoaDa403() throws Exception {
            mvc.perform(get("/v1/compras/parcelas").param("de", "2026-08").param("ate", "2027-11").param("pessoa", "BRUNO"))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(compraService);
        }

        @Test
        void comprasDeOutraPessoaDa403() throws Exception {
            mvc.perform(get("/v1/compras").param("pessoa", "BRUNO"))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(compraService);
        }

        @Test
        void criarDa201ComMensagem() throws Exception {
            mvc.perform(post("/v1/compras").contentType(JSON).content(COMPRA))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.mensagem").value("Cadastro realizado com sucesso."));
            verify(compraService).salvar(any());
        }

        @Test
        void criarInvalidaDa400ComAMensagemDoServico() throws Exception {
            doThrow(new RegraDeNegocioException("O nome do produto é obrigatório")).when(compraService).salvar(any());

            mvc.perform(post("/v1/compras").contentType(JSON).content(COMPRA))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O nome do produto é obrigatório"));
        }

        @Test
        void criarSemNomeDoProdutoDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/compras").contentType(JSON).content(COMPRA.replace("\"tv\"", "\" \"")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O nome do produto é obrigatório"));
            verifyNoInteractions(compraService);
        }

        @Test
        void criarComFaturaEscolhidaLevaOMesAoServico() throws Exception {
            mvc.perform(post("/v1/compras").contentType(JSON).content(COMPRA.replace("\"numeroParcelas\":2", "\"numeroParcelas\":2,\"primeiraFatura\":\"2026-03\"")))
                    .andExpect(status().isCreated());
            verify(compraService).salvar(argThat(c -> YearMonth.of(2026, 3).equals(c.primeiraFatura())));
        }

        @Test
        void criarComFaturaForaDoFormatoDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/compras").contentType(JSON).content(COMPRA.replace("\"numeroParcelas\":2", "\"numeroParcelas\":2,\"primeiraFatura\":\"2026/03\"")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(compraService);
        }

        @Test
        void registrosTrazemAPrimeiraFaturaComoAnoEMes() throws Exception {
            when(compraService.buscarTodos(null, null)).thenReturn(List.of(new CompraRegistroResponse(UUID.randomUUID(), "TV", BigDecimal.TEN,
                    LocalDate.of(2026, 12, 27), YearMonth.of(2027, 2), 1, "ANA", "NUBANK", null, null)));

            mvc.perform(get("/v1/compras")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].primeiraFatura").value("2027-02"));
        }

        @Test
        void editarComParcelasDemaisDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/compras/" + UUID.randomUUID()).contentType(JSON).content(COMPRA.replace("\"numeroParcelas\":2", "\"numeroParcelas\":121")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O número de parcelas deve ser no máximo 120"));
            verifyNoInteractions(compraService);
        }

        @Test
        void corpoIlegivelDa400() throws Exception {
            mvc.perform(post("/v1/compras").contentType(JSON).content("{nao é json"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Dados inválidos na requisição"));
        }

        @Test
        void editar() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(put("/v1/compras/" + id).contentType(JSON).content(COMPRA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.mensagem").value("Compra editada com sucesso."));
            verify(compraService).editar(eq(id), any());
        }

        @Test
        void idInvalidoDa400() throws Exception {
            mvc.perform(delete("/v1/compras/abc")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").exists());
        }

        @Test
        void excluirDa204() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(delete("/v1/compras/" + id)).andExpect(status().isNoContent());
            verify(compraService).remover(id);
        }

        @Test
        void excluirInexistenteDa404() throws Exception {
            doThrow(new RecursoNaoEncontradoException("Compra não encontrada")).when(compraService).remover(any());

            mvc.perform(delete("/v1/compras/" + UUID.randomUUID()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").value("Compra não encontrada"));
        }

        @Test
        void urlAntigaNaoExisteMais() throws Exception {
            mvc.perform(get("/v1/compra/2026/11/ANA/TODOS/TODOS")).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").exists());
        }
    }

    @Nested
    class Cartoes {

        @Test
        void criarSemNomeDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/cartoes").contentType(JSON).content("{\"nome\":\"\",\"diaVencimento\":10}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o nome do cartão"));
            verifyNoInteractions(cartaoService);
        }

        @Test
        void atualizarComDiaInvalidoDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/cartoes/" + UUID.randomUUID()).contentType(JSON).content("{\"nome\":\"C6\",\"diaVencimento\":32}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O dia de vencimento vai de 1 a 31"));
            verifyNoInteractions(cartaoService);
        }

        @Test
        void marcarFaturaSemDizerSeEstaPagaDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/cartoes/" + UUID.randomUUID() + "/faturas/2026/12").contentType(JSON).content("{\"dataPagamento\":\"2026-12-10\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe se a fatura está paga"));
            verifyNoInteractions(cartaoService);
        }

        @Test
        void criarValidoChamaOServicoComONomeSemEspacos() throws Exception {
            mvc.perform(post("/v1/cartoes").contentType(JSON).content("{\"nome\":\"  NUBANK \",\"diaFechamento\":25,\"diaVencimento\":10}"))
                    .andExpect(status().isCreated());
            verify(cartaoService).criar(new CartaoDtos.CartaoInput("NUBANK", 25, 10));
        }
    }

    @Nested
    class Despesas {

        @Test
        void doAno() throws Exception {
            when(despesaService.buscarDespesasAnuais("2026", "ANA")).thenReturn(new DespesaAnualResponse("ANA", "2026",
                    Map.of("01", new DespesaResponse(BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO))));

            mvc.perform(get("/v1/despesas/2026").param("pessoa", "ANA"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.despesasPorMes.01.valorMes").value(1));
        }

        @Test
        void despesasDeOutraPessoaDa403() throws Exception {
            mvc.perform(get("/v1/despesas/2026").param("pessoa", "BRUNO"))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(despesaService);
        }

        @Test
        void anoSemDespesaDa404() throws Exception {
            when(despesaService.buscarDespesasAnuais("2026", "ANA")).thenReturn(new DespesaAnualResponse("ANA", "2026", Map.of()));
            mvc.perform(get("/v1/despesas/2026").param("pessoa", "ANA")).andExpect(status().isNotFound());
        }
    }

    @Nested
    class Filtros {

        private final List<FiltroResponse> itens = List.of(new FiltroResponse("A", "a"));

        @Test
        void cadaFiltroChamaOServicoCerto() throws Exception {
            when(filtroService.buscarAnos(Login.ANA_ID)).thenReturn(itens);
            when(filtroService.buscarMeses("2026", Login.ANA_ID)).thenReturn(itens);
            when(filtroService.buscarCartoes("2026", "11", "ANA")).thenReturn(itens);
            when(filtroService.buscarCategorias()).thenReturn(itens);
            when(filtroService.buscarTiposDeLancamentos()).thenReturn(List.of(new TipoDeLancamentoResponse("A", "a", 25, 5)));

            for (String url : List.of("/v1/filtros/anos", "/v1/filtros/meses?ano=2026",
                    "/v1/filtros/cartoes?ano=2026&mes=11&pessoa=ANA", "/v1/filtros/categorias", "/v1/filtros/tipos-lancamento")) {
                mvc.perform(get(url)).andExpect(status().isOk())
                        .andExpect(jsonPath("$[0].codigo").value("A"))
                        .andExpect(jsonPath("$[0].descricao").value("a"));
            }
        }

        @Test
        void anosEMesesDoUsuarioComumOlhamSoAsParcelasDele() throws Exception {
            mvc.perform(get("/v1/filtros/anos")).andExpect(status().isOk());
            mvc.perform(get("/v1/filtros/meses").param("ano", "2026")).andExpect(status().isOk());

            verify(filtroService).buscarAnos(Login.ANA_ID);
            verify(filtroService).buscarMeses("2026", Login.ANA_ID);
        }

        @Test
        void anosEMesesDoAdminOlhamTodasAsParcelas() throws Exception {
            Login.comoAdmin();
            mvc.perform(get("/v1/filtros/anos")).andExpect(status().isOk());
            mvc.perform(get("/v1/filtros/meses").param("ano", "2026")).andExpect(status().isOk());

            verify(filtroService).buscarAnos(null);
            verify(filtroService).buscarMeses("2026", null);
        }

        @Test
        void pessoasFiltraParaQuemNaoEAdmin() throws Exception {
            when(filtroService.buscarPessoas("2026", "11"))
                    .thenReturn(List.of(new FiltroResponse("ANA", "ANA"), new FiltroResponse("BRUNO", "BRUNO")));

            mvc.perform(get("/v1/filtros/pessoas").param("ano", "2026").param("mes", "11"))
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].codigo").value("ANA"));

            Login.comoAdmin();
            mvc.perform(get("/v1/filtros/pessoas").param("ano", "2026").param("mes", "11"))
                    .andExpect(jsonPath("$.length()").value(2));
        }

        @Test
        void cartoesDeOutraPessoaDa403() throws Exception {
            mvc.perform(get("/v1/filtros/cartoes").param("ano", "2026").param("mes", "11").param("pessoa", "BRUNO"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    class FaturasERendas {

        private static final String CARTAO = "00000000-0000-0000-0000-0000000000c1";

        @Test
        void faturasDoPeriodo() throws Exception {
            when(faturaService.doPeriodo(1L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 1))).thenReturn(List.of(
                    new FaturaResponse(UUID.fromString(CARTAO), "CARTAO TESTE", "2026-11", LocalDate.of(2026, 11, 10),
                            new BigDecimal("150.50"), true, LocalDate.of(2026, 11, 5))));

            mvc.perform(get("/v1/faturas").param("pessoaId", "1").param("de", "2026-01").param("ate", "2026-12"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].cartaoId").value(CARTAO))
                    .andExpect(jsonPath("$[0].cartao").value("CARTAO TESTE"))
                    .andExpect(jsonPath("$[0].competencia").value("2026-11"))
                    .andExpect(jsonPath("$[0].vencimento").value("2026-11-10"))
                    .andExpect(jsonPath("$[0].total").value(150.5))
                    .andExpect(jsonPath("$[0].paga").value(true))
                    .andExpect(jsonPath("$[0].dataPagamento").value("2026-11-05"));
        }

        @Test
        void faturasComMesInvalidoDa400() throws Exception {
            mvc.perform(get("/v1/faturas").param("pessoaId", "1").param("de", "11/2026").param("ate", "2026-12"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O campo de deve estar no formato aaaa-mm"));
            verifyNoInteractions(faturaService);
        }

        @Test
        void marcarFaturaDoCartao() throws Exception {
            when(faturaService.marcar(eq(UUID.fromString(CARTAO)), eq(LocalDate.of(2026, 11, 1)), any()))
                    .thenReturn(new SituacaoDaFatura(2026, 11, true, LocalDate.of(2026, 11, 10)));

            mvc.perform(put("/v1/faturas/2026/11/cartoes/" + CARTAO).contentType(JSON)
                            .content("{\"paga\":true,\"dataPagamento\":\"2026-11-10\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.paga").value(true))
                    .andExpect(jsonPath("$.dataPagamento").value("2026-11-10"));
        }

        @Test
        void faturaSemDizerSeEstaPagaDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/faturas/2026/11/cartoes/" + CARTAO).contentType(JSON).content("{\"dataPagamento\":\"2026-11-10\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe se a fatura está paga"));
            verifyNoInteractions(faturaService);
        }

        @Test
        void renda() throws Exception {
            when(rendaService.obter(1L, LocalDate.of(2026, 2, 1)))
                    .thenReturn(new RendaResponse("2026-02", new BigDecimal("5000.00"), "2026-01", true, false));

            mvc.perform(get("/v1/rendas/2026/2").param("pessoaId", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valor").value(5000.0))
                    .andExpect(jsonPath("$.herdada").value(true))
                    .andExpect(jsonPath("$.doCadastro").value(false));

            mvc.perform(put("/v1/rendas/2026/2").param("pessoaId", "1").contentType(JSON).content("{\"valor\":10}"))
                    .andExpect(status().isOk());
            verify(rendaService).salvar(eq(1L), eq(LocalDate.of(2026, 2, 1)), any());
        }

        @Test
        void dadosDeOutraPessoaDa403() throws Exception {
            mvc.perform(get("/v1/faturas").param("pessoaId", "2").param("de", "2026-11").param("ate", "2026-11")).andExpect(status().isForbidden());
            mvc.perform(get("/v1/rendas/2026/11").param("pessoaId", "2")).andExpect(status().isForbidden());
        }

        @Test
        void mesInvalidoDa400() throws Exception {
            mvc.perform(get("/v1/rendas/2026/13").param("pessoaId", "1"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Mês inválido: 13"));
            mvc.perform(put("/v1/faturas/2026/13/cartoes/" + CARTAO).contentType(JSON).content("{\"paga\":true}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Mês inválido: 13"));
        }
    }

    @Nested
    class Contas {

        @Test
        void listarECriar() throws Exception {
            mvc.perform(get("/v1/contas").param("pessoaId", "1")).andExpect(status().isOk());
            verify(contaService).listar(1L);

            mvc.perform(post("/v1/contas").contentType(JSON).content(CONTA_VALIDA)).andExpect(status().isCreated());
        }

        @Test
        void criarSemDescricaoDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/contas").contentType(JSON).content(CONTA_VALIDA.replace("\"Internet\"", "\" \"")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A descrição é obrigatória"));
            verifyNoInteractions(contaService);
        }

        @Test
        void editarComValorZeroDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/contas/" + UUID.randomUUID()).contentType(JSON).content(CONTA_VALIDA.replace("129.90", "0")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O valor deve ser maior que zero"));
            verifyNoInteractions(contaService);
        }

        @Test
        void criarTiraOsEspacosDaDescricao() throws Exception {
            mvc.perform(post("/v1/contas").contentType(JSON).content(CONTA_VALIDA.replace("\"Internet\"", "\"  Internet \"")))
                    .andExpect(status().isCreated());
            verify(contaService).criar(argThat(c -> c.descricao().equals("Internet")));
        }

        @Test
        void anteciparSemParcelasDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/contas/" + UUID.randomUUID() + "/antecipacao").contentType(JSON).content("{\"valorPago\":10}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe quantas parcelas foram antecipadas"));
            verifyNoInteractions(contaService);
        }

        @Test
        void lancamentoComValorNegativoDa400SemChamarOServico() throws Exception {
            mvc.perform(patch("/v1/contas/lancamentos/" + UUID.randomUUID()).contentType(JSON).content("{\"valor\":-1}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O valor deve ser maior que zero"));
            verifyNoInteractions(contaService);
        }

        @Test
        void lancamentosConvertemAsCompetencias() throws Exception {
            mvc.perform(get("/v1/contas/lancamentos").param("pessoaId", "1").param("de", "2026-01").param("ate", "2026-03"))
                    .andExpect(status().isOk());
            verify(contaService).lancamentos(1L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 1));
        }

        @Test
        void competenciaMalFormadaDa400() throws Exception {
            mvc.perform(get("/v1/contas/lancamentos").param("pessoaId", "1").param("de", "jan").param("ate", "2026-03"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O campo de deve estar no formato aaaa-mm"));
        }

        @Test
        void anteciparEDesfazerAsUltimasParcelas() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(post("/v1/contas/" + id + "/antecipacao").contentType(JSON)
                            .content("{\"parcelas\":5,\"valorPago\":2350.00,\"dataPagamento\":\"2026-12-01\"}"))
                    .andExpect(status().isOk());
            verify(contaService).antecipar(eq(id), argThat(a -> a.parcelas() == 5
                    && a.valorPago().compareTo(new BigDecimal("2350.00")) == 0
                    && a.dataPagamento().equals(LocalDate.of(2026, 12, 1))));

            mvc.perform(delete("/v1/contas/" + id + "/antecipacao")).andExpect(status().isOk());
            verify(contaService).desfazerAntecipacao(id);
        }

        @Test
        void extratoDoFinanciamento() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(get("/v1/contas/" + id + "/extrato")).andExpect(status().isOk());
            verify(contaService).extrato(id);
        }

        @Test
        void excluirDa204() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(delete("/v1/contas/" + id).param("aPartirDe", "2026-05")).andExpect(status().isNoContent());
            verify(contaService).excluir(id, LocalDate.of(2026, 5, 1));
        }
    }

    @Nested
    class GeracaoSolar {

        @Test
        void saudeDevolveASituacaoOsAlertasEAUltimaLeitura() throws Exception {
            when(geracaoService.saude()).thenReturn(new com.kowalski.casaapi.geracao.SaudeDoSolar.SaudeSolar(
                    com.kowalski.casaapi.geracao.SaudeDoSolar.SituacaoSolar.PROBLEMA,
                    List.of(new com.kowalski.casaapi.geracao.SaudeDoSolar.AlertaSolar(
                            com.kowalski.casaapi.geracao.SaudeDoSolar.TipoAlertaSolar.SEM_DADOS, "Título", "Detalhe.")),
                    java.time.LocalDateTime.of(2026, 12, 23, 10, 12)));

            mvc.perform(get("/v1/geracao-solar/saude"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.situacao").value("PROBLEMA"))
                    .andExpect(jsonPath("$.alertas[0].tipo").value("SEM_DADOS"))
                    .andExpect(jsonPath("$.alertas[0].titulo").value("Título"))
                    .andExpect(jsonPath("$.alertas[0].detalhe").value("Detalhe."))
                    .andExpect(jsonPath("$.ultimaLeitura").value("2026-12-23T10:12:00"));
        }

        @Test
        void retornoDevolveAEconomiaEORetornoDoMesEscolhido() throws Exception {
            when(retornoDoSolarService.retorno(2026, 12)).thenReturn(new com.kowalski.casaapi.geracao.RetornoDoSolar.RetornoSolar(
                    new java.math.BigDecimal("0.95"), 312.4, 5812.3, 7400.0, 420.0, java.time.YearMonth.of(2025, 11),
                    new java.math.BigDecimal("296.78"), new java.math.BigDecimal("5521.69"), new java.math.BigDecimal("7030.00"),
                    new java.math.BigDecimal("25000.00"), 0.2812, 26));

            mvc.perform(get("/v1/geracao-solar/retorno").param("ano", "2026").param("mes", "12"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tarifa").value(0.95))
                    .andExpect(jsonPath("$.kwhDoMes").value(312.4))
                    .andExpect(jsonPath("$.kwhDoAno").value(5812.3))
                    .andExpect(jsonPath("$.kwhDesdeAInstalacao").value(7400.0))
                    .andExpect(jsonPath("$.kwhDoMesNoAnoPassado").value(420.0))
                    .andExpect(jsonPath("$.desde").value("2025-11"))
                    .andExpect(jsonPath("$.economiaDoMes").value(296.78))
                    .andExpect(jsonPath("$.economiaDoAno").value(5521.69))
                    .andExpect(jsonPath("$.economiaDesdeAInstalacao").value(7030.0))
                    .andExpect(jsonPath("$.custo").value(25000.0))
                    .andExpect(jsonPath("$.devolvido").value(0.2812))
                    .andExpect(jsonPath("$.mesesParaPagar").value(26));
        }

        @Test
        void retornoComMesInvalidoE400() throws Exception {
            mvc.perform(get("/v1/geracao-solar/retorno").param("ano", "2026").param("mes", "13"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void retornoComMesZeroE400() throws Exception {
            mvc.perform(get("/v1/geracao-solar/retorno").param("ano", "2026").param("mes", "0"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value(containsString("O mês vai de 1 a 12")));
        }

        @Test
        void retornoComOHomeAssistantForaE503() throws Exception {
            when(retornoDoSolarService.retorno(2026, 12))
                    .thenThrow(new com.kowalski.casaapi.comum.ServicoIndisponivelException("Histórico do Home Assistant indisponível", null));

            mvc.perform(get("/v1/geracao-solar/retorno").param("ano", "2026").param("mes", "12"))
                    .andExpect(status().isServiceUnavailable());
        }

        @Test
        void gravarOSistemaComDadoRecusadoE400ComAMensagem() throws Exception {
            when(retornoDoSolarService.salvar(any()))
                    .thenThrow(new com.kowalski.casaapi.comum.RegraDeNegocioException("A data da instalação não pode ser no futuro"));

            mvc.perform(put("/v1/geracao-solar/sistema").contentType(JSON).content("{\"instaladoEm\":\"2099-01-01\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A data da instalação não pode ser no futuro"));
        }

        @Test
        void gravarOSistemaSemCorpoApagaOCadastro() throws Exception {
            when(retornoDoSolarService.salvar(null))
                    .thenReturn(new com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema(null, null));

            mvc.perform(put("/v1/geracao-solar/sistema").contentType(JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.custo").isEmpty());
            verify(retornoDoSolarService).salvar(null);
        }

        @Test
        void sistemaDevolveOCustoEADataDaInstalacao() throws Exception {
            when(retornoDoSolarService.sistema()).thenReturn(new com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema(
                    new java.math.BigDecimal("25000.00"), LocalDate.of(2025, 11, 10)));

            mvc.perform(get("/v1/geracao-solar/sistema"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.custo").value(25000.0))
                    .andExpect(jsonPath("$.instaladoEm").value("2025-11-10"));
        }

        @Test
        void gravarOSistemaRecebeOCustoEAData() throws Exception {
            var sistema = new com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema(
                    new java.math.BigDecimal("25000.00"), LocalDate.of(2025, 11, 10));
            when(retornoDoSolarService.salvar(sistema)).thenReturn(sistema);

            mvc.perform(put("/v1/geracao-solar/sistema").contentType(JSON)
                            .content("{\"custo\":25000.00,\"instaladoEm\":\"2025-11-10\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.instaladoEm").value("2025-11-10"));
        }

        @Test
        void doMesPassaAnoEMesNaOrdem() throws Exception {
            when(geracaoService.doMes(2025, 3)).thenReturn(new GeracaoMensalResponse(List.of(), Year.of(2025), Month.MARCH));

            mvc.perform(get("/v1/geracao-solar/2025/3"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("\"ano\":\"2025\"")))
                    .andExpect(content().string(containsString("\"mes\":\"MARCH\"")));
        }

        @Test
        void doAno() throws Exception {
            when(geracaoService.doAno(2025)).thenReturn(List.of(new GeracaoMesAnoResponse(Month.JANUARY, Year.of(2025), 3.5)));

            mvc.perform(get("/v1/geracao-solar/2025"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("\"month\":\"JANUARY\"")))
                    .andExpect(content().string(containsString("\"year\":\"2025\"")))
                    .andExpect(jsonPath("$[0].value").value(3.5));
        }

        @Test
        void doDia() throws Exception {
            when(geracaoService.doDia(LocalDate.of(2025, 1, 2))).thenReturn(new GeracaoDiariaResponse(List.of(), null));

            mvc.perform(get("/v1/geracao-solar").param("data", "2025-01-02")).andExpect(status().isOk());
            mvc.perform(get("/v1/geracao-solar").param("data", "02/01/2025")).andExpect(status().isBadRequest());
        }

        @Test
        void naoAceitaMaisGravarLeituras() throws Exception {
            mvc.perform(post("/v1/geracao-solar").contentType(JSON).content("{\"gerado\":1.5,\"potencia\":300}"))
                    .andExpect(status().isMethodNotAllowed());
        }

        @Test
        void importarRelatorioAnualRecebeOAnoEAProducaoDeCadaMesEmJson() throws Exception {
            when(geracaoService.importarRelatorioAnual(any()))
                    .thenReturn(List.of(new GeracaoMesAnoResponse(Month.JANUARY, Year.of(2024), 100.5)));

            mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(JSON)
                            .content("{\"ano\":\"2024\",\"1\":\"100.50\",\"2\":200.25,\"3\":\"\"}"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("\"month\":\"JANUARY\"")))
                    .andExpect(jsonPath("$[0].value").value(100.5));

            var relatorio = org.mockito.ArgumentCaptor.forClass(com.kowalski.casaapi.geracao.RelatorioAnual.class);
            verify(geracaoService).importarRelatorioAnual(relatorio.capture());
            assertThat(relatorio.getValue().ano()).isEqualTo(Year.of(2024));
            assertThat(relatorio.getValue().producaoPorMes()).containsOnlyKeys(Month.JANUARY, Month.FEBRUARY);
        }

        @Test
        void relatorioAnualInvalidoResponde400ComAMensagem() throws Exception {
            mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(JSON).content("{\"1\":\"100\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o ano do relatório"));
            mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(JSON).content("{\"ano\":\"2024\",\"1\":\"abc\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Produção inválida no mês 1: abc"));
            mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(JSON).content("[1, 2]"))
                    .andExpect(status().isBadRequest());
            mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(JSON)).andExpect(status().isBadRequest());
            verify(geracaoService, never()).importarRelatorioAnual(any());
        }

        @Test
        void historicoForaDoArResponde503() throws Exception {
            when(geracaoService.doDia(LocalDate.of(2025, 1, 2)))
                    .thenThrow(new ServicoIndisponivelException("Histórico do Home Assistant indisponível", null));

            mvc.perform(get("/v1/geracao-solar").param("data", "2025-01-02"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.mensagem").value("Histórico do Home Assistant indisponível"));
        }
    }

    @Nested
    class Servidor {

        private final ServidorEstatisticasResponse.Faixa faixa = new ServidorEstatisticasResponse.Faixa(1.0, 2.0, 3.0);
        private final ServidorEstatisticasResponse resumo =
                new ServidorEstatisticasResponse(1440, faixa, faixa, faixa, faixa, 5.0, 0.2, 10L, 20L, 30L, 40L, 58.0, 47.0);

        @Test
        void agora() throws Exception {
            when(servidorService.agora()).thenReturn(new ServidorAgoraResponse(null, "casa", null, null, 60,
                    new ServidorAgoraResponse.Cpu(12.5, 0.1, List.of()), new ServidorAgoraResponse.Carga(1, 1, 1, 100),
                    new ServidorAgoraResponse.Memoria(100, 50, 50, 0, 0, 0), List.of(), null, List.of(), List.of(),
                    new ServidorAgoraResponse.DiscoIo(0, 0),
                    new ServidorAgoraResponse.Pressao(1.5, 0.0, 0.0, 0.4, 0.2), 3.0, List.of(), 100.0, List.of(), 1.2, 0,
                    List.of(new ServidorAgoraResponse.DiscoForaDoAr("Mídia", "/mnt/teste")), true));

            mvc.perform(get("/v1/servidor/agora"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.host").value("casa"))
                    .andExpect(jsonPath("$.cpu.usoPct").value(12.5))
                    .andExpect(jsonPath("$.memoria.pct").value(50.0))
                    .andExpect(jsonPath("$.containers").doesNotExist())
                    .andExpect(jsonPath("$.pressao.cpu").value(1.5))
                    .andExpect(jsonPath("$.cpuLimitePct").value(100.0))
                    .andExpect(jsonPath("$.discosForaDoAr[0].nome").value("Mídia"))
                    .andExpect(jsonPath("$.discosForaDoAr[0].caminho").value("/mnt/teste"))
                    .andExpect(jsonPath("$.discosConferidos").value(true));
        }

        @Test
        void previsaoDosDiscos() throws Exception {
            when(servidorService.previsaoDosDiscos()).thenReturn(List.of(new ServidorPrevisaoDiscoResponse("Mídia", 2048, 45)));

            mvc.perform(get("/v1/servidor/discos/previsao")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].nome").value("Mídia"))
                    .andExpect(jsonPath("$[0].crescimentoPorDia").value(2048))
                    .andExpect(jsonPath("$[0].diasParaEncher").value(45));
        }

        @Test
        void previsaoComOBancoForaDoArDa503() throws Exception {
            when(servidorService.previsaoDosDiscos()).thenThrow(new ServicoIndisponivelException("Banco indisponível", null));

            mvc.perform(get("/v1/servidor/discos/previsao")).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.mensagem").value("Banco indisponível"));
        }

        @Test
        void diaUsaHojeComoPadrao() throws Exception {
            when(servidorService.dia(any())).thenAnswer(i -> new ServidorDiaResponse(i.getArgument(0), resumo, List.of(), List.of(), List.of()));

            mvc.perform(get("/v1/servidor/dia")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").value(LocalDate.now(RelogioConfig.FUSO_DA_CASA).toString()))
                    .andExpect(jsonPath("$.resumo.cpu.max").value(3.0))
                    .andExpect(jsonPath("$.resumo.discoTemperaturaMax").value(58.0))
                    .andExpect(jsonPath("$.resumo.hdTemperaturaMax").value(47.0));
            mvc.perform(get("/v1/servidor/dia").param("data", "2026-11-01")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").value("2026-11-01"));
            mvc.perform(get("/v1/servidor/dia").param("data", "01/11/2026")).andExpect(status().isBadRequest());
        }

        @Test
        void diasUsaOsUltimos30DiasComoPadrao() throws Exception {
            when(servidorService.dias(any(), any())).thenReturn(List.of(new ServidorResumoDiaResponse(LocalDate.of(2026, 11, 15), resumo)));

            mvc.perform(get("/v1/servidor/dias")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].data").value("2026-11-15"))
                    .andExpect(jsonPath("$[0].resumo.amostras").value(1440));
            verify(servidorService).dias(LocalDate.now(RelogioConfig.FUSO_DA_CASA).minusDays(29), LocalDate.now(RelogioConfig.FUSO_DA_CASA));

            mvc.perform(get("/v1/servidor/dias").param("de", "2026-11-01").param("ate", "2026-11-10"));
            verify(servidorService).dias(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10));
        }

        @Test
        void bancoForaDoArDa503ComMensagem() throws Exception {
            when(servidorService.dia(any())).thenThrow(new ServicoIndisponivelException("O banco do monitoramento (MariaDB) está indisponível", null));

            mvc.perform(get("/v1/servidor/dia"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.mensagem").value("O banco do monitoramento (MariaDB) está indisponível"));
        }
    }

    @Nested
    class Pihole {

        private static final String RAIZ = "/v1/servidor/pihole";

        @Test
        void consultasRepassaOsFiltrosComPadroes() throws Exception {
            when(piholeService.consultas(any())).thenReturn(new com.kowalski.casaapi.pihole.PiholeDtos.PaginaConsultas(List.of(), 7L, 10, 3));

            mvc.perform(get(RAIZ + "/consultas").param("dominio", "*.exemplo.com").param("situacao", "GRAVITY"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cursor").value(7))
                    .andExpect(jsonPath("$.filtradas").value(3));
            verify(piholeService).consultas(new com.kowalski.casaapi.pihole.PiholeDtos.FiltroConsultas(
                    "*.exemplo.com", null, null, "GRAVITY", 0, null, 100));
        }

        @Test
        void bloqueioExigeLigadoETempoValido() throws Exception {
            mvc.perform(put(RAIZ + "/bloqueio").contentType(JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe se o bloqueio fica ligado"));
            mvc.perform(put(RAIZ + "/bloqueio").contentType(JSON).content("{\"ligado\":false,\"segundos\":0}"))
                    .andExpect(status().isBadRequest());
            mvc.perform(put(RAIZ + "/bloqueio").contentType(JSON).content("{\"ligado\":false,\"segundos\":90000}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Pause por no máximo um dia"));
            verifyNoInteractions(piholeService);
        }

        @Test
        void pausarPorCincoMinutos() throws Exception {
            when(piholeService.alterarBloqueio(any())).thenReturn(new com.kowalski.casaapi.pihole.PiholeDtos.Bloqueio(
                    com.kowalski.casaapi.pihole.EstadoBloqueio.DESLIGADO, 300L));

            mvc.perform(put(RAIZ + "/bloqueio").contentType(JSON).content("{\"ligado\":false,\"segundos\":300}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estado").value("DESLIGADO"))
                    .andExpect(jsonPath("$.segundosRestantes").value(300));
        }

        @Test
        void novoDominioValidaOsCampos() throws Exception {
            mvc.perform(post(RAIZ + "/dominios").contentType(JSON).content("{\"dominio\":\" \",\"tipo\":\"BLOQUEADO\",\"forma\":\"EXATO\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o domínio"));
            mvc.perform(post(RAIZ + "/dominios").contentType(JSON).content("{\"dominio\":\"x.com\",\"tipo\":\"OUTRO\",\"forma\":\"EXATO\"}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(piholeService);
        }

        @Test
        void novoDominioCriado() throws Exception {
            when(piholeService.adicionarDominio(any())).thenReturn(new com.kowalski.casaapi.pihole.PiholeDtos.Dominio(4, "x.com",
                    com.kowalski.casaapi.pihole.TipoDominio.BLOQUEADO, com.kowalski.casaapi.pihole.FormaDominio.EXATO,
                    null, true, List.of(0), null, null));

            mvc.perform(post(RAIZ + "/dominios").contentType(JSON).content("{\"dominio\":\"x.com\",\"tipo\":\"BLOQUEADO\",\"forma\":\"EXATO\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(4))
                    .andExpect(jsonPath("$.tipo").value("BLOQUEADO"));
        }

        @Test
        void novaListaPrecisaDeEnderecoHttp() throws Exception {
            mvc.perform(post(RAIZ + "/listas").contentType(JSON).content("{\"endereco\":\"ftp://x\",\"tipo\":\"BLOQUEIO\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O endereço precisa começar com http:// ou https://"));
            verifyNoInteractions(piholeService);
        }

        @Test
        void removerDevolve204() throws Exception {
            mvc.perform(delete(RAIZ + "/dominios/4")).andExpect(status().isNoContent());
            mvc.perform(delete(RAIZ + "/listas/2")).andExpect(status().isNoContent());
            mvc.perform(delete(RAIZ + "/mensagens/9")).andExpect(status().isNoContent());
            verify(piholeService).removerDominio(4);
            verify(piholeService).removerLista(2);
            verify(piholeService).apagarMensagem(9);
        }

        @Test
        void piholeForaDoArDa503EAtualizacaoRodandoDa409() throws Exception {
            when(piholeService.resumo()).thenThrow(new com.kowalski.casaapi.comum.ServicoIndisponivelException("Pi-hole indisponível no momento", null));
            when(piholeService.atualizarListas()).thenThrow(new com.kowalski.casaapi.comum.PiholeRecusouException("O Pi-hole recusou: já rodando"));

            mvc.perform(get(RAIZ + "/resumo")).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.mensagem").value("Pi-hole indisponível no momento"));
            mvc.perform(post(RAIZ + "/listas/atualizar")).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.mensagem").value("O Pi-hole recusou: já rodando"));
        }
    }

    @Nested
    class Pessoas {

        @Test
        void buscarInexistenteDa404ComMensagem() throws Exception {
            doThrow(new RecursoNaoEncontradoException("Pessoa não encontrada")).when(pessoaService).excluir(99L);

            mvc.perform(delete("/v1/pessoas/99")).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").value("Pessoa não encontrada"));
        }

        @Test
        void criarAtualizarExcluir() throws Exception {
            PessoaResponse ana = PessoaResponse.de(Login.pessoa(1L, "ANA"));
            when(pessoaService.criar(any())).thenReturn(ana);
            when(pessoaService.atualizar(eq(1L), any())).thenReturn(ana);
            String corpo = "{\"nome\":\"Ana\",\"email\":\"ana@x.com\"}";

            mvc.perform(post("/v1/pessoas").contentType(JSON).content(corpo)).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.nome").value("ANA"))
                    .andExpect(jsonPath("$.senhaHash").doesNotExist());
            mvc.perform(put("/v1/pessoas/1").contentType(JSON).content(corpo)).andExpect(status().isOk());
            mvc.perform(delete("/v1/pessoas/1")).andExpect(status().isNoContent());
            verify(pessoaService).excluir(1L);
        }

        @Test
        void criarSemNomeDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/pessoas").contentType(JSON).content("{\"nome\":\" \",\"email\":\"ana@x.com\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O nome é obrigatório"));
            verifyNoInteractions(pessoaService);
        }

        @Test
        void atualizarSemEmailDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/pessoas/1").contentType(JSON).content("{\"nome\":\"Ana\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O e-mail é obrigatório"));
            verifyNoInteractions(pessoaService);
        }
    }

    @Nested
    class ContasEdicao {

        @Test
        void editarRepassaOMesDeInicio() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(put("/v1/contas/" + id).param("aPartirDe", "2026-12").contentType(JSON).content(CONTA_VALIDA))
                    .andExpect(status().isOk());
            verify(contaService).editar(eq(id), any(), eq(LocalDate.of(2026, 12, 1)));
        }

        @Test
        void editarSemMesDeInicioPassaNulo() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(put("/v1/contas/" + id).contentType(JSON).content(CONTA_VALIDA)).andExpect(status().isOk());
            verify(contaService).editar(eq(id), any(), isNull());
        }

        @Test
        void atualizarLancamento() throws Exception {
            UUID id = UUID.randomUUID();
            mvc.perform(patch("/v1/contas/lancamentos/" + id).contentType(JSON).content("{\"paga\":true}"))
                    .andExpect(status().isOk());
            verify(contaService).atualizarLancamento(eq(id), any());
        }
    }

    @Nested
    class PessoasLista {

        @Test
        void listarDevolveOsCamposSemASenha() throws Exception {
            Pessoa ana = Login.pessoa(1L, "ANA");
            com(ana, "senhaHash", "hash");
            when(pessoaService.listar()).thenReturn(List.of(PessoaResponse.de(ana)));

            mvc.perform(get("/v1/pessoas")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(1))
                    .andExpect(jsonPath("$[0].nome").value("ANA"))
                    .andExpect(jsonPath("$[0].email").value("ana@exemplo.com"))
                    .andExpect(jsonPath("$[0].papel").value("USUARIO"))
                    .andExpect(jsonPath("$[0].ativo").value(true))
                    .andExpect(jsonPath("$[0].temAcesso").value(true))
                    .andExpect(jsonPath("$[0].senhaHash").doesNotExist());
        }
    }

    @Nested
    class ServidorHostEEventos {

        @Test
        void hostDevolveOMapaDoServico() throws Exception {
            when(servidorService.host()).thenReturn(Map.of("desatualizado", false));
            mvc.perform(get("/v1/servidor/host")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.desatualizado").value(false));
        }

        @Test
        void eventosUsaOsUltimos7DiasComoPadrao() throws Exception {
            when(servidorService.eventos(any(), any())).thenReturn(List.of(
                    new ServidorEventoResponse(java.time.LocalDateTime.of(2026, 11, 15, 3, 41), "backup", "sucesso", "ok")));

            mvc.perform(get("/v1/servidor/eventos")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].quando").value("2026-11-15T03:41:00"))
                    .andExpect(jsonPath("$[0].tipo").value("backup"))
                    .andExpect(jsonPath("$[0].nivel").value("sucesso"))
                    .andExpect(jsonPath("$[0].mensagem").value("ok"));
            verify(servidorService).eventos(LocalDate.now(RelogioConfig.FUSO_DA_CASA).minusDays(6), LocalDate.now(RelogioConfig.FUSO_DA_CASA));

            mvc.perform(get("/v1/servidor/eventos").param("de", "2026-11-01").param("ate", "2026-11-10"));
            verify(servidorService).eventos(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10));
        }
    }

    @Nested
    class Internet {

        @Test
        void agoraDevolveOMapaDoServico() throws Exception {
            when(internetService.agora()).thenReturn(Map.of("desatualizado", true));
            mvc.perform(get("/v1/servidor/internet")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.desatualizado").value(true));
        }

        @Test
        void diaUsaHojeComoPadrao() throws Exception {
            mvc.perform(get("/v1/servidor/internet/dia")).andExpect(status().isOk());
            verify(internetService).dia(LocalDate.now(RelogioConfig.FUSO_DA_CASA));
            mvc.perform(get("/v1/servidor/internet/dia").param("data", "2026-11-01")).andExpect(status().isOk());
            verify(internetService).dia(LocalDate.of(2026, 11, 1));
        }

        @Test
        void diasEVelocidadeUsamOsUltimos30Dias() throws Exception {
            mvc.perform(get("/v1/servidor/internet/dias")).andExpect(status().isOk());
            verify(internetService).dias(LocalDate.now(RelogioConfig.FUSO_DA_CASA).minusDays(29), LocalDate.now(RelogioConfig.FUSO_DA_CASA));
            mvc.perform(get("/v1/servidor/internet/velocidade")).andExpect(status().isOk());
            verify(internetService).velocidade(LocalDate.now(RelogioConfig.FUSO_DA_CASA).minusDays(29), LocalDate.now(RelogioConfig.FUSO_DA_CASA));

            mvc.perform(get("/v1/servidor/internet/velocidade").param("de", "2026-11-01").param("ate", "2026-11-10"));
            verify(internetService).velocidade(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10));
        }

        @Test
        void dataInvalidaDa400() throws Exception {
            mvc.perform(get("/v1/servidor/internet/dia").param("data", "01/11/2026")).andExpect(status().isBadRequest());
        }
    }

    @Nested
    class Ventilacao {

        @Test
        void diasUsaOsUltimos30Dias() throws Exception {
            mvc.perform(get("/v1/servidor/ventilacao/dias")).andExpect(status().isOk());
            verify(ventilacaoService).dias(LocalDate.now(RelogioConfig.FUSO_DA_CASA).minusDays(29), LocalDate.now(RelogioConfig.FUSO_DA_CASA));
        }

        @Test
        void leituraValidaChegaAoServico() throws Exception {
            mvc.perform(post("/v1/servidor/ventilacao").contentType(JSON).content("{\"tomada\":\"on\"}"))
                    .andExpect(status().isNoContent());
            verify(ventilacaoService).registrar(new VentilacaoResponse.Leitura("on", null, null, null, null, null, null, null, null));
        }

        @Test
        void leituraSemTomadaDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/servidor/ventilacao").contentType(JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("tomada deve ser um de [on, off, unavailable, unknown]"));
            verifyNoInteractions(ventilacaoService);
        }

        @Test
        void leituraComTomadaDesconhecidaDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/servidor/ventilacao").contentType(JSON).content("{\"tomada\":\"ligada\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("tomada deve ser um de [on, off, unavailable, unknown]"));
            verifyNoInteractions(ventilacaoService);
        }
    }

    @Nested
    class ArCondicionado {

        private final LocalDate hoje = LocalDate.now(RelogioConfig.FUSO_DA_CASA);

        @Test
        void gravaAsLeiturasEnviadasPeloHa() throws Exception {
            mvc.perform(post("/v1/ar-condicionado").contentType(JSON).content("""
                            {"aparelhos":[{"aparelho":"climate.ar_condicionado_quarto","nome":"Quarto","modo":"cool",
                              "ajustado":23,"ambiente":25.0,"filtro":62,"potencia":1169}]}"""))
                    .andExpect(status().isNoContent());
            verify(arCondicionadoService).registrar(new ArCondicionadoDtos.Envio(List.of(new ArCondicionadoDtos.Leitura(
                    "climate.ar_condicionado_quarto", "Quarto", "cool", 23.0, 25.0, 62.0, 1169.0))));
        }

        @Test
        void leituraInvalidaDa400() throws Exception {
            org.mockito.Mockito.doThrow(new RegraDeNegocioException("modo deve ser um de ..."))
                    .when(arCondicionadoService).registrar(org.mockito.ArgumentMatchers.any());
            mvc.perform(post("/v1/ar-condicionado").contentType(JSON)
                            .content("{\"aparelhos\":[{\"aparelho\":\"climate.q\",\"modo\":\"turbo\"}]}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("modo deve ser um de ..."));
        }

        @Test
        void envioSemAparelhosDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/ar-condicionado").contentType(JSON).content("{\"aparelhos\":[]}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Envie ao menos um aparelho"));
            verifyNoInteractions(arCondicionadoService);
        }

        @Test
        void leituraDeAparelhoInvalidoDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/ar-condicionado").contentType(JSON)
                            .content("{\"aparelhos\":[{\"aparelho\":\"sensor.q\",\"modo\":\"cool\"}]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("aparelho deve ser o entity_id de um clima do Home Assistant (climate.xxx)"));
            verifyNoInteractions(arCondicionadoService);
        }

        @Test
        void programaECancelaODesligamento() throws Exception {
            mvc.perform(put("/v1/ar-condicionado/desligar-em").contentType(JSON).content("{\"aparelho\":\"climate.q\",\"horas\":2}"))
                    .andExpect(status().isNoContent());
            mvc.perform(put("/v1/ar-condicionado/desligar-em").contentType(JSON).content("{\"aparelho\":\"climate.q\",\"horas\":null}"))
                    .andExpect(status().isNoContent());

            verify(programacaoDoAr).desligarEm("climate.q", 2);
            verify(programacaoDoAr).desligarEm("climate.q", null);
        }

        @Test
        void gravaEApagaOLimiteDeHorasLigado() throws Exception {
            mvc.perform(put("/v1/ar-condicionado/limite-ligado").contentType(JSON).content("{\"aparelho\":\"climate.q\",\"horas\":16}"))
                    .andExpect(status().isNoContent());
            mvc.perform(put("/v1/ar-condicionado/limite-ligado").contentType(JSON).content("{\"aparelho\":\"climate.q\"}"))
                    .andExpect(status().isNoContent());

            verify(programacaoDoAr).limiteLigado("climate.q", 16);
            verify(programacaoDoAr).limiteLigado("climate.q", null);
        }

        @Test
        void programacaoDeOutroAparelhoDa400SemChamarOServico() throws Exception {
            for (String caminho : List.of("/v1/ar-condicionado/desligar-em", "/v1/ar-condicionado/limite-ligado")) {
                for (String corpo : List.of("{\"aparelho\":\"switch.tomada\",\"horas\":4}", "{\"horas\":4}")) {
                    mvc.perform(put(caminho).contentType(JSON).content(corpo)).andExpect(status().isBadRequest())
                            .andExpect(jsonPath("$.mensagem").value("Aparelho inválido"));
                }
            }
            verifyNoInteractions(programacaoDoAr);
        }

        @Test
        void programacaoRecusadaDa400ComAMensagem() throws Exception {
            doThrow(new RegraDeNegocioException("Só dá para programar com o ar ligado")).when(programacaoDoAr).desligarEm("climate.q", 1);
            mvc.perform(put("/v1/ar-condicionado/desligar-em").contentType(JSON).content("{\"aparelho\":\"climate.q\",\"horas\":1}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Só dá para programar com o ar ligado"));
        }

        @Test
        void etiquetaForaDaFaixaDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/ar-condicionado/potencia-nominal").contentType(JSON).content("{\"aparelho\":\"climate.q\",\"watts\":99}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A potência da etiqueta deve ficar entre 100 e 20000 W"));
            verifyNoInteractions(arCondicionadoService);
        }

        @Test
        void comandoSemAcaoDa400SemChamarOHa() throws Exception {
            mvc.perform(post("/v1/ar-condicionado/comando").contentType(JSON).content("{\"aparelho\":\"climate.q\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe a ação: LIGAR, DESLIGAR, TEMPERATURA ou MODO"));
            verifyNoInteractions(controleDoAr);
        }

        @Test
        void agoraDevolveAparelhosEAlertas() throws Exception {
            var desde = java.time.LocalDateTime.of(2026, 12, 14, 12, 20);
            when(arCondicionadoService.agora()).thenReturn(new ArCondicionadoDtos.Agora(
                    List.of(new ArCondicionadoDtos.Aparelho("climate.q", "Quarto", "cool", true, 23.0, 25.0, 8.0,
                            Esforco.MAXIMO, desde, false, desde, true, 312, 160, 7, 1169.0, 4.2, 1000.0, 1600.0,
                            desde.plusHours(8), desde.minusHours(1), 16)),
                    List.of(new ArCondicionadoDtos.Alerta("climate.q", "Quarto", ArCondicionadoDtos.Nivel.CRITICO,
                            ArCondicionadoDtos.TipoAlerta.COMPRESSOR_NO_MAXIMO, "t", "d", desde))));
            mvc.perform(get("/v1/ar-condicionado")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.aparelhos[0].esforco").value("MAXIMO"))
                    .andExpect(jsonPath("$.aparelhos[0].minutosNoMaximo").value(160))
                    .andExpect(jsonPath("$.aparelhos[0].desdeAntes").value(true))
                    .andExpect(jsonPath("$.aparelhos[0].minutosSemConexao").value(7))
                    .andExpect(jsonPath("$.aparelhos[0].potencia").value(1169.0))
                    .andExpect(jsonPath("$.aparelhos[0].kwhHoje").value(4.2))
                    .andExpect(jsonPath("$.aparelhos[0].potenciaNominal").value(1000.0))
                    .andExpect(jsonPath("$.aparelhos[0].referencia").value(1600.0))
                    .andExpect(jsonPath("$.aparelhos[0].desligaEm").value("2026-12-14T20:20:00"))
                    .andExpect(jsonPath("$.aparelhos[0].naoDesligouEm").value("2026-12-14T11:20:00"))
                    .andExpect(jsonPath("$.aparelhos[0].limiteLigadoHoras").value(16))
                    .andExpect(jsonPath("$.aparelhos[0].recebidoEm").value("2026-12-14T12:20:00"))
                    .andExpect(jsonPath("$.alertas[0].nivel").value("CRITICO"))
                    .andExpect(jsonPath("$.alertas[0].tipo").value("COMPRESSOR_NO_MAXIMO"));
        }

        @Test
        void cadastraAPotenciaDaEtiqueta() throws Exception {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/v1/ar-condicionado/potencia-nominal")
                            .contentType(JSON).content("{\"aparelho\":\"climate.q\",\"watts\":1500}"))
                    .andExpect(status().isNoContent());
            verify(arCondicionadoService).definirPotenciaNominal("climate.q", 1500.0);
        }

        @Test
        void mandaOComandoParaOHa() throws Exception {
            mvc.perform(post("/v1/ar-condicionado/comando").contentType(JSON)
                            .content("{\"aparelho\":\"climate.q\",\"acao\":\"TEMPERATURA\",\"temperatura\":23}"))
                    .andExpect(status().isNoContent());
            verify(controleDoAr).enviar(new ArCondicionadoDtos.Comando("climate.q",
                    ArCondicionadoDtos.Comando.Acao.TEMPERATURA, 23.0, null));
        }

        @Test
        void comandoRecusadoDa400ComAMensagem() throws Exception {
            org.mockito.Mockito.doThrow(new RegraDeNegocioException("O ar não aceitou esse comando"))
                    .when(controleDoAr).enviar(org.mockito.ArgumentMatchers.any());
            mvc.perform(post("/v1/ar-condicionado/comando").contentType(JSON)
                            .content("{\"aparelho\":\"climate.q\",\"acao\":\"MODO\",\"modo\":\"heat\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O ar não aceitou esse comando"));
        }

        @Test
        void acaoDesconhecidaDa400SemChamarOHa() throws Exception {
            mvc.perform(post("/v1/ar-condicionado/comando").contentType(JSON)
                            .content("{\"aparelho\":\"climate.q\",\"acao\":\"XPTO\"}"))
                    .andExpect(status().isBadRequest());
            org.mockito.Mockito.verifyNoInteractions(controleDoAr);
        }

        @Test
        void haForaDoArNoComandoDa503() throws Exception {
            org.mockito.Mockito.doThrow(new ServicoIndisponivelException("Home Assistant indisponível no momento", null))
                    .when(controleDoAr).enviar(org.mockito.ArgumentMatchers.any());
            mvc.perform(post("/v1/ar-condicionado/comando").contentType(JSON)
                            .content("{\"aparelho\":\"climate.q\",\"acao\":\"LIGAR\"}"))
                    .andExpect(status().isServiceUnavailable());
        }

        @Test
        void semLeiturasDa503() throws Exception {
            when(arCondicionadoService.agora()).thenThrow(new ServicoIndisponivelException("Nenhuma leitura", null));
            mvc.perform(get("/v1/ar-condicionado")).andExpect(status().isServiceUnavailable());
        }

        @Test
        void diaUsaHojeComoPadraoOuADataPedida() throws Exception {
            mvc.perform(get("/v1/ar-condicionado/dia")).andExpect(status().isOk());
            verify(arCondicionadoService).dia(hoje);
            mvc.perform(get("/v1/ar-condicionado/dia").param("data", "2026-12-01")).andExpect(status().isOk());
            verify(arCondicionadoService).dia(LocalDate.of(2026, 12, 1));
        }

        @Test
        void diasInformaOsMinutosSemPotencia() throws Exception {
            when(arCondicionadoService.dias(any(), any())).thenReturn(List.of(new ArCondicionadoDtos.ResumoDia(
                    LocalDate.of(2026, 12, 14), "climate.q", "Quarto", 312, 160, 1400, 23.0, 25.0, 4.2, 35)));
            mvc.perform(get("/v1/ar-condicionado/dias")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].minutosComDados").value(1400))
                    .andExpect(jsonPath("$[0].minutosSemPotencia").value(35));
        }

        @Test
        void solInformaOConsumoEAParteQueCabeNaGeracao() throws Exception {
            when(arCondicionadoService.sol(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7)))
                    .thenReturn(List.of(new ArCondicionadoDtos.ComSol("climate.q", 12.5, 4.1)));
            mvc.perform(get("/v1/ar-condicionado/sol").param("de", "2026-12-01").param("ate", "2026-12-07"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].aparelho").value("climate.q"))
                    .andExpect(jsonPath("$[0].kwh").value(12.5))
                    .andExpect(jsonPath("$[0].kwhComSol").value(4.1));
            mvc.perform(get("/v1/ar-condicionado/sol")).andExpect(status().isOk());
            verify(arCondicionadoService).sol(hoje.minusDays(29), hoje);
        }

        @Test
        void diasEHorasUsamOsUltimos30Dias() throws Exception {
            mvc.perform(get("/v1/ar-condicionado/dias")).andExpect(status().isOk());
            verify(arCondicionadoService).dias(hoje.minusDays(29), hoje);
            mvc.perform(get("/v1/ar-condicionado/horas")).andExpect(status().isOk());
            verify(arCondicionadoService).horas(hoje.minusDays(29), hoje);
        }

        @Test
        void diasEHorasAceitamOIntervalo() throws Exception {
            mvc.perform(get("/v1/ar-condicionado/dias").param("de", "2026-12-01").param("ate", "2026-12-07"))
                    .andExpect(status().isOk());
            verify(arCondicionadoService).dias(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7));
            mvc.perform(get("/v1/ar-condicionado/horas").param("ate", "2026-12-07")).andExpect(status().isOk());
            verify(arCondicionadoService).horas(LocalDate.of(2026, 11, 8), LocalDate.of(2026, 12, 7));
        }

        @Test
        void dataInvalidaDa400() throws Exception {
            mvc.perform(get("/v1/ar-condicionado/dia").param("data", "14/12/2026")).andExpect(status().isBadRequest());
        }
    }

    @Nested
    class Passagens {

        private static final String ROTA = "{\"nome\":\"FOR-GRU\",\"origem\":[\"FOR\"],\"destino\":[\"GRU\"]}";

        @Test
        void listarUsa30DiasComoPadrao() throws Exception {
            mvc.perform(get("/v1/passagens")).andExpect(status().isOk());
            verify(passagensService).listar(30);
            mvc.perform(get("/v1/passagens").param("dias", "0")).andExpect(status().isOk());
            verify(passagensService).listar(0);
        }

        @Test
        void criarEditarERemoverRota() throws Exception {
            when(rotasPassagemService.criar(any())).thenReturn(Map.of("id", 7));
            mvc.perform(post("/v1/passagens/rotas").contentType(JSON).content(ROTA))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(7));
            verify(rotasPassagemService).criar(argThat(r -> "FOR-GRU".equals(r.nome()) && r.origem().equals(List.of("FOR"))));

            mvc.perform(put("/v1/passagens/rotas/7").contentType(JSON).content(ROTA)).andExpect(status().isOk());
            verify(rotasPassagemService).atualizar(eq(7L), any());

            mvc.perform(delete("/v1/passagens/rotas/7")).andExpect(status().isNoContent());
            verify(rotasPassagemService).remover(7L, false);
            mvc.perform(delete("/v1/passagens/rotas/7").param("historico", "true")).andExpect(status().isNoContent());
            verify(rotasPassagemService).remover(7L, true);
        }

        @Test
        void rotaComNomeLongoDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/passagens/rotas").contentType(JSON)
                            .content("{\"nome\":\"" + "n".repeat(81) + "\",\"origem\":[\"FOR\"],\"destino\":[\"GRU\"]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe um nome de até 80 letras"));
            verifyNoInteractions(rotasPassagemService);
        }

        @Test
        void pausarERetomarARota() throws Exception {
            when(rotasPassagemService.definirAtiva(7L, false)).thenReturn(Map.of("id", 7, "ativa", false));
            mvc.perform(put("/v1/passagens/rotas/7/ativa").contentType(JSON).content("{\"ativa\":false}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.ativa").value(false));
            when(rotasPassagemService.definirAtiva(7L, true)).thenThrow(new RegraDeNegocioException("Todas as datas passaram"));
            mvc.perform(put("/v1/passagens/rotas/7/ativa").contentType(JSON).content("{\"ativa\":true}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Todas as datas passaram"));
        }

        @Test
        void pausarSemDizerASituacaoDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/passagens/rotas/7/ativa").contentType(JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe se a rota fica ativa"));
            verifyNoInteractions(rotasPassagemService);
        }

        @Test
        void rotaComDiaDaSemanaForaDaFaixaDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/passagens/rotas").contentType(JSON)
                            .content("{\"nome\":\"FOR-GRU\",\"origem\":[\"FOR\"],\"destino\":[\"GRU\"],"
                                    + "\"janela\":{\"inicio\":\"2027-03-01\",\"fim\":\"2027-03-31\",\"diasSemana\":[7]}}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Dia da semana deve ficar entre 0 e 6"));
            verifyNoInteractions(rotasPassagemService);
        }

        @Test
        void rotaChegaAoServicoComONomeSemEspacosRepetidos() throws Exception {
            mvc.perform(post("/v1/passagens/rotas").contentType(JSON)
                            .content("{\"nome\":\"  FOR   GRU \",\"origem\":[\"FOR\"],\"destino\":[\"GRU\"]}"))
                    .andExpect(status().isCreated());
            verify(rotasPassagemService).criar(argThat(r -> "FOR GRU".equals(r.nome())));
        }

        private static final String COMPRA =
                "{\"origem\":\"for\",\"destino\":\"GRU\",\"ida\":\"2027-03-10\",\"volta\":\"2027-03-17\",\"valorPago\":1234.50}";

        private static CompraDePassagem comprada() {
            return new CompraDePassagem(40, "FOR-GRU", "FOR", "GRU", LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 17), null,
                    new BigDecimal("1234.50"), 1500, java.time.OffsetDateTime.parse("2026-12-24T12:00:00Z"), true,
                    java.util.UUID.randomUUID(), null);
        }

        @Test
        void comprasSemOIdDoCompromisso() throws Exception {
            when(comprasDePassagemService.listar()).thenReturn(List.of(comprada()));
            mvc.perform(get("/v1/passagens/compras")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(40)).andExpect(jsonPath("$[0].ida").value("2027-03-10"))
                    .andExpect(jsonPath("$[0].valorPago").value(1234.5)).andExpect(jsonPath("$[0].mediaDaEpoca").value(1500))
                    .andExpect(jsonPath("$[0].naMinhaAgenda").value(true)).andExpect(jsonPath("$[0].compromissoId").doesNotExist())
                    .andExpect(jsonPath("$[0].viagemNaAgenda").doesNotExist());

            when(comprasDePassagemService.listar()).thenThrow(new ServicoIndisponivelException("Compras indisponíveis", null));
            mvc.perform(get("/v1/passagens/compras")).andExpect(status().isServiceUnavailable());
        }

        @Test
        void registrarEditarEDesfazerCompra() throws Exception {
            when(comprasDePassagemService.registrar(any())).thenReturn(new CompraGravada(comprada(), true));
            mvc.perform(post("/v1/passagens/compras").contentType(JSON)
                            .content("{\"rotaId\":7,\"naAgenda\":true,\"compra\":" + COMPRA + "}"))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.compra.rota").value("FOR-GRU"))
                    .andExpect(jsonPath("$.falhouNaAgenda").value(true));
            verify(comprasDePassagemService).registrar(argThat(n -> n.rotaId() == 7 && n.naAgenda()
                    && "FOR".equals(n.compra().origem()) && n.compra().volta().equals(LocalDate.of(2027, 3, 17))));

            mvc.perform(put("/v1/passagens/compras/40").contentType(JSON).content(COMPRA)).andExpect(status().isOk());
            verify(comprasDePassagemService).atualizar(eq(40L), argThat(c -> c.valorPago().compareTo(new BigDecimal("1234.5")) == 0));

            mvc.perform(delete("/v1/passagens/compras/40")).andExpect(status().isNoContent());
            verify(comprasDePassagemService).desfazer(40L, false);
            mvc.perform(delete("/v1/passagens/compras/40").param("tirarDaAgenda", "true")).andExpect(status().isNoContent());
            verify(comprasDePassagemService).desfazer(40L, true);

            doThrow(new RecursoNaoEncontradoException("Compra 9 não encontrada")).when(comprasDePassagemService).desfazer(9L, false);
            mvc.perform(delete("/v1/passagens/compras/9")).andExpect(status().isNotFound());
        }

        @Test
        void compraInvalidaDa400SemChamarOServico() throws Exception {
            for (var caso : Map.of(
                    "{\"rotaId\":7}", "Informe a compra",
                    "{\"compra\":" + COMPRA + "}", "Informe a rota",
                    "{\"rotaId\":7,\"compra\":" + COMPRA.replace("1234.50", "0") + "}",
                    "O valor pago deve ficar entre 0,01 e 1.000.000, com até 2 casas").entrySet())
                mvc.perform(post("/v1/passagens/compras").contentType(JSON).content(caso.getKey()))
                        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value(caso.getValue()));
            mvc.perform(put("/v1/passagens/compras/40").contentType(JSON).content(COMPRA.replace("for", "fo")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe a origem com 3 letras (ex.: FOR)"));
            verifyNoInteractions(comprasDePassagemService);
        }
    }

    @Nested
    class Precos {

        private static final String PRODUTO = """
                {"nome":"iPhone 17 Pro Max","termoBusca":"iphone 17 pro max","deveConter":["256gb"],"precoAlvo":8999.90}
                """;

        @Test
        void painelUsa30DiasComoPadrao() throws Exception {
            mvc.perform(get("/v1/precos")).andExpect(status().isOk());
            verify(precosService).painel(30);
            mvc.perform(get("/v1/precos").param("dias", "0")).andExpect(status().isOk());
            verify(precosService).painel(0);
        }

        @Test
        void criarEditarEExcluirProduto() throws Exception {
            mvc.perform(post("/v1/precos/produtos").contentType(JSON).content(PRODUTO)).andExpect(status().isCreated());
            verify(precosService).criar(argThat(p -> "iPhone 17 Pro Max".equals(p.nome())
                    && p.precoAlvo().compareTo(new BigDecimal("8999.90")) == 0 && p.deveConter().equals(List.of("256gb"))));

            mvc.perform(put("/v1/precos/produtos/7").contentType(JSON).content(PRODUTO)).andExpect(status().isOk());
            verify(precosService).atualizar(eq(7L), any());

            mvc.perform(delete("/v1/precos/produtos/7")).andExpect(status().isNoContent());
            verify(precosService).remover(7L);
        }

        @Test
        void pausarERetomarTemCaminhoProprio() throws Exception {
            mvc.perform(put("/v1/precos/produtos/7/ativo").contentType(JSON).content("{\"ativo\":false}"))
                    .andExpect(status().isOk());
            verify(precosService).definirAtivo(7L, false);
            mvc.perform(put("/v1/precos/produtos/7/ativo").contentType(JSON).content("{\"ativo\":true}"))
                    .andExpect(status().isOk());
            verify(precosService).definirAtivo(7L, true);

            mvc.perform(put("/v1/precos/produtos/7/ativo").contentType(JSON).content("{}")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe se o produto fica ativo"));

            when(precosService.definirAtivo(9L, true)).thenThrow(new RecursoNaoEncontradoException("Produto 9 não encontrado"));
            mvc.perform(put("/v1/precos/produtos/9/ativo").contentType(JSON).content("{\"ativo\":true}"))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.mensagem").value("Produto 9 não encontrado"));
        }

        @Test
        void palavrasDoAnuncioErrado() throws Exception {
            when(precosService.palavrasDoAnuncio(7L, "Console 1TB + Vitrine"))
                    .thenReturn(List.of(new PalavraDoAnuncio("vitrine", 4, List.of("Console 1TB + Vitrine"))));
            mvc.perform(get("/v1/precos/produtos/7/palavras-do-anuncio").param("titulo", "Console 1TB + Vitrine"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$[0].palavra").value("vitrine"))
                    .andExpect(jsonPath("$[0].precos").value(4))
                    .andExpect(jsonPath("$[0].anuncios[0]").value("Console 1TB + Vitrine"));

            mvc.perform(get("/v1/precos/produtos/7/palavras-do-anuncio")).andExpect(status().isBadRequest());

            when(precosService.palavrasDoAnuncio(7L, "x"))
                    .thenThrow(new RecursoNaoEncontradoException("Anúncio não encontrado neste produto"));
            mvc.perform(get("/v1/precos/produtos/7/palavras-do-anuncio").param("titulo", "x")).andExpect(status().isNotFound());

            when(precosService.palavrasDoAnuncio(7L, "y"))
                    .thenThrow(new ServicoIndisponivelException("Histórico de preços indisponível (Postgres)", null));
            mvc.perform(get("/v1/precos/produtos/7/palavras-do-anuncio").param("titulo", "y"))
                    .andExpect(status().isServiceUnavailable());
        }

        @Test
        void proibirPalavraDoAnuncioErrado() throws Exception {
            when(precosService.proibirPalavra(7L, "vitrine")).thenReturn(new PrecosApagados(4));
            mvc.perform(post("/v1/precos/produtos/7/palavras-proibidas").contentType(JSON).content("{\"palavra\":\"vitrine\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.precosApagados").value(4));

            for (String vazia : List.of("{}", "{\"palavra\":\"  \"}")) {
                mvc.perform(post("/v1/precos/produtos/7/palavras-proibidas").contentType(JSON).content(vazia))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.mensagem").value("Escolha a palavra a proibir"));
            }
            mvc.perform(post("/v1/precos/produtos/7/palavras-proibidas").contentType(JSON)
                            .content("{\"palavra\":\"" + "a".repeat(81) + "\"}")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A palavra pode ter até 80 letras"));

            when(precosService.proibirPalavra(7L, "console")).thenThrow(new RegraDeNegocioException("faz parte da busca"));
            mvc.perform(post("/v1/precos/produtos/7/palavras-proibidas").contentType(JSON).content("{\"palavra\":\"console\"}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("faz parte da busca"));
        }

        private static final String COMPRA = """
                {"valorPago":1234.50,"loja":"Loja Teste","compradoEm":"2026-12-20"}""";

        private static CompraDeProduto comprado() {
            return new CompraDeProduto(40, 7L, "Produto Teste", "Loja Teste", new BigDecimal("1234.5"), new BigDecimal("1500.25"),
                    LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 27));
        }

        @Test
        void comprasTrazemAMediaDaEpocaEOPrazoDaVigia() throws Exception {
            when(comprasDeProdutoService.listar()).thenReturn(List.of(comprado()));
            mvc.perform(get("/v1/precos/compras")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(40)).andExpect(jsonPath("$[0].produtoId").value(7))
                    .andExpect(jsonPath("$[0].produto").value("Produto Teste")).andExpect(jsonPath("$[0].loja").value("Loja Teste"))
                    .andExpect(jsonPath("$[0].valorPago").value(1234.5)).andExpect(jsonPath("$[0].mediaDaEpoca").value(1500.25))
                    .andExpect(jsonPath("$[0].compradoEm").value("2026-12-20"))
                    .andExpect(jsonPath("$[0].vigiarAte").value("2026-12-27"));

            when(comprasDeProdutoService.listar()).thenThrow(new ServicoIndisponivelException("Compras indisponíveis", null));
            mvc.perform(get("/v1/precos/compras")).andExpect(status().isServiceUnavailable());
        }

        @Test
        void registrarEditarEDesfazerCompra() throws Exception {
            when(comprasDeProdutoService.registrar(any())).thenReturn(comprado());
            mvc.perform(post("/v1/precos/compras").contentType(JSON)
                            .content("{\"produtoId\":7,\"vigiar\":true,\"compra\":" + COMPRA + "}"))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(40));
            verify(comprasDeProdutoService).registrar(argThat(n -> n.produtoId() == 7 && n.vigiar()
                    && "Loja Teste".equals(n.compra().loja()) && n.compra().compradoEm().equals(LocalDate.of(2026, 12, 20))));

            mvc.perform(put("/v1/precos/compras/40").contentType(JSON).content(COMPRA)).andExpect(status().isOk());
            verify(comprasDeProdutoService).atualizar(eq(40L), argThat(c -> c.valorPago().compareTo(new BigDecimal("1234.5")) == 0));

            mvc.perform(delete("/v1/precos/compras/40")).andExpect(status().isNoContent());
            verify(comprasDeProdutoService).desfazer(40L);
        }

        @Test
        void compraDesconhecidaDevolve404() throws Exception {
            var naoAchada = new RecursoNaoEncontradoException("Compra 9 não encontrada");
            doThrow(naoAchada).when(comprasDeProdutoService).desfazer(9L);
            when(comprasDeProdutoService.atualizar(eq(9L), any())).thenThrow(naoAchada);
            mvc.perform(delete("/v1/precos/compras/9")).andExpect(status().isNotFound());
            mvc.perform(put("/v1/precos/compras/9").contentType(JSON).content(COMPRA)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").value("Compra 9 não encontrada"));
        }

        @Test
        void compraInvalidaDa400SemChamarOServico() throws Exception {
            String valor = "O valor pago deve ficar entre 0,01 e 1.000.000, com até 2 casas";
            for (var caso : Map.of(
                    "{\"produtoId\":7}", "Informe a compra",
                    "{\"compra\":" + COMPRA + "}", "Informe o produto",
                    "{\"produtoId\":7,\"compra\":" + COMPRA.replace("1234.50", "0") + "}", valor).entrySet())
                mvc.perform(post("/v1/precos/compras").contentType(JSON).content(caso.getKey()))
                        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value(caso.getValue()));
            mvc.perform(put("/v1/precos/compras/40").contentType(JSON).content(COMPRA.replace("1234.50", "-1")))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value(valor));
            verifyNoInteractions(comprasDeProdutoService);
        }

        @Test
        void produtoSemNomeOuComPrecoNegativoEhRecusado() throws Exception {
            mvc.perform(post("/v1/precos/produtos").contentType(JSON).content("{\"termoBusca\":\"x\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o nome do produto"));
            mvc.perform(post("/v1/precos/produtos").contentType(JSON)
                            .content("{\"nome\":\"x\",\"termoBusca\":\"x\",\"precoAlvo\":-1}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O preço-alvo precisa ser maior que zero"));
            verify(precosService, never()).criar(any());
        }

        @Test
        void produtoInexistenteDevolve404() throws Exception {
            doThrow(new RecursoNaoEncontradoException("Produto 9 não encontrado")).when(precosService).remover(9L);
            mvc.perform(delete("/v1/precos/produtos/9")).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.mensagem").value("Produto 9 não encontrado"));
        }
    }

    @Nested
    class Veiculos {

        private static final String CARRO = """
                {"apelido":"Amarok","codigoFipe":"005329-5","anoModelo":"2011-3",
                 "ficha":{"placa":"abc-1d23","potenciaCv":180,"consumoCidade":9.5}}
                """;

        @Test
        void listaComFichaEHistorico() throws Exception {
            var id = UUID.randomUUID();
            var ficha = new com.kowalski.casaapi.veiculo.VeiculoDtos.FichaTecnica("ABC1D23", "Prata", null, 180, null,
                    new BigDecimal("9.5"), null, 45000, null, "https://exemplo.test/manual.pdf");
            when(veiculoService.listar()).thenReturn(List.of(new com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoResponse(
                    id, "Amarok", "005329-5", "2011-3", "VW - VolksWagen", "AMAROK", 2011, "Diesel", ficha,
                    new BigDecimal("59777.00"), "11/2026",
                    List.of(new com.kowalski.casaapi.veiculo.VeiculoDtos.PontoFipe("11/2026", new BigDecimal("59777.00"))),
                    java.time.Instant.parse("2026-11-30T12:00:00Z"),
                    new com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemResponse(id, 45000, LocalDate.of(2026, 12, 23), 900),
                    List.of(new com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoResponse(id,
                            com.kowalski.casaapi.veiculo.TipoDeCuidado.REVISAO, null, "Revisão", LocalDate.of(2027, 5, 15), 50000,
                            LocalDate.of(2027, 6, 7), null, com.kowalski.casaapi.veiculo.SituacaoDoCuidado.EM_DIA,
                            List.of(new com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoResponse(id, LocalDate.of(2026, 8, 5),
                                    new BigDecimal("1250.00"))))))));

            mvc.perform(get("/v1/veiculos")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].quilometragem.km").value(45000))
                    .andExpect(jsonPath("$[0].quilometragem.data").value("2026-12-23"))
                    .andExpect(jsonPath("$[0].quilometragem.kmPorMes").value(900))
                    .andExpect(jsonPath("$[0].cuidados[0].tipo").value("REVISAO"))
                    .andExpect(jsonPath("$[0].cuidados[0].titulo").value("Revisão"))
                    .andExpect(jsonPath("$[0].cuidados[0].proximaData").value("2027-05-15"))
                    .andExpect(jsonPath("$[0].cuidados[0].proximaKm").value(50000))
                    .andExpect(jsonPath("$[0].cuidados[0].previsaoPorKm").value("2027-06-07"))
                    .andExpect(jsonPath("$[0].cuidados[0].situacao").value("EM_DIA"))
                    .andExpect(jsonPath("$[0].id").value(id.toString()))
                    .andExpect(jsonPath("$[0].codigoFipe").value("005329-5"))
                    .andExpect(jsonPath("$[0].ficha.placa").value("ABC1D23"))
                    .andExpect(jsonPath("$[0].ficha.potenciaCv").value(180))
                    .andExpect(jsonPath("$[0].ficha.manualUrl").value("https://exemplo.test/manual.pdf"))
                    .andExpect(jsonPath("$[0].cuidados[0].feitos[0].id").value(id.toString()))
                    .andExpect(jsonPath("$[0].cuidados[0].feitos[0].data").value("2026-08-05"))
                    .andExpect(jsonPath("$[0].cuidados[0].feitos[0].valor").value(1250.0))
                    .andExpect(jsonPath("$[0].valorAtual").value(59777.0))
                    .andExpect(jsonPath("$[0].historico[0].mesReferencia").value("11/2026"));
        }

        @Test
        void cadastrarDevolve201() throws Exception {
            mvc.perform(post("/v1/veiculos").contentType(JSON).content(CARRO)).andExpect(status().isCreated());
            verify(veiculoService).criar(argThat(v -> "005329-5".equals(v.codigoFipe())
                    && "abc-1d23".equals(v.ficha().placa()) && v.ficha().potenciaCv() == 180));
        }

        @Test
        void codigoFipeInvalidoDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/veiculos").contentType(JSON)
                            .content("{\"apelido\":\"Carro\",\"codigoFipe\":\"12345\",\"anoModelo\":\"2011-3\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Código FIPE inválido (ex.: 005329-5)"));
            verify(veiculoService, never()).criar(any());
        }

        @Test
        void fipeForaDoArDa503() throws Exception {
            when(veiculoService.marcas()).thenThrow(new com.kowalski.casaapi.comum.ServicoIndisponivelException(
                    "Tabela FIPE indisponível no momento", null));
            mvc.perform(get("/v1/veiculos/fipe/marcas")).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.mensagem").value("Tabela FIPE indisponível no momento"));
        }

        @Test
        void consultaPorCodigoEAno() throws Exception {
            mvc.perform(get("/v1/veiculos/fipe/codigos/005329-5/anos/2011-3")).andExpect(status().isOk());
            verify(veiculoService).consultar("005329-5", "2011-3");
            mvc.perform(get("/v1/veiculos/fipe/marcas/59/modelos/5585/anos")).andExpect(status().isOk());
            verify(veiculoService).anos("59", "5585");
        }
    }

    @Nested
    class CuidadosDoCarro {

        private final UUID carro = UUID.randomUUID();
        private final UUID item = UUID.randomUUID();

        @Test
        void adicionarEAlterarDevolvem204() throws Exception {
            String revisao = "{\"tipo\":\"REVISAO\",\"nome\":\"Troca de óleo\",\"proximaData\":\"2027-05-15\",\"proximaKm\":50000}";
            var esperado = new com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput(
                    com.kowalski.casaapi.veiculo.TipoDeCuidado.REVISAO, "Troca de óleo", LocalDate.of(2027, 5, 15), 50000);

            mvc.perform(post("/v1/veiculos/" + carro + "/cuidados").contentType(JSON).content(revisao))
                    .andExpect(status().isNoContent());
            mvc.perform(put("/v1/veiculos/" + carro + "/cuidados/" + item).contentType(JSON).content(revisao))
                    .andExpect(status().isNoContent());

            verify(cuidadoService).adicionar(carro, esperado);
            verify(cuidadoService).alterar(carro, item, esperado);
        }

        @Test
        void marcarComoFeitoAceitaFicarSemProximaVez() throws Exception {
            mvc.perform(post("/v1/veiculos/" + carro + "/cuidados/" + item + "/feito").contentType(JSON).content("{}"))
                    .andExpect(status().isNoContent());

            verify(cuidadoService).concluir(carro, item,
                    new com.kowalski.casaapi.veiculo.CuidadoDtos.ConclusaoInput(null, null, null, null));
        }

        @Test
        void excluirDevolve204() throws Exception {
            mvc.perform(delete("/v1/veiculos/" + carro + "/cuidados/" + item)).andExpect(status().isNoContent());

            verify(cuidadoService).remover(carro, item);
        }

        @Test
        void marcarComoFeitoLevaADataEOValor() throws Exception {
            mvc.perform(post("/v1/veiculos/" + carro + "/cuidados/" + item + "/feito").contentType(JSON)
                            .content("{\"feitoEm\":\"2026-08-05\",\"valor\":1250.5}"))
                    .andExpect(status().isNoContent());

            verify(cuidadoService).concluir(carro, item, new com.kowalski.casaapi.veiculo.CuidadoDtos.ConclusaoInput(
                    null, null, LocalDate.of(2026, 8, 5), new BigDecimal("1250.5")));
        }

        @Test
        void historicoDoCuidadoIncluiAlteraEApaga() throws Exception {
            var feito = UUID.randomUUID();
            String feitos = "/v1/veiculos/" + carro + "/cuidados/" + item + "/feitos";
            String corpo = "{\"data\":\"2026-08-05\",\"valor\":1250.5}";
            var esperado = new com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoInput(LocalDate.of(2026, 8, 5), new BigDecimal("1250.5"));

            mvc.perform(post(feitos).contentType(JSON).content(corpo)).andExpect(status().isNoContent());
            mvc.perform(put(feitos + "/" + feito).contentType(JSON).content(corpo)).andExpect(status().isNoContent());
            mvc.perform(delete(feitos + "/" + feito)).andExpect(status().isNoContent());

            verify(cuidadoService).adicionarFeito(carro, item, esperado);
            verify(cuidadoService).alterarFeito(carro, item, feito, esperado);
            verify(cuidadoService).removerFeito(carro, item, feito);
        }

        @Test
        void historicoComDadosInvalidosDa400SemChamarOServico() throws Exception {
            String feitos = "/v1/veiculos/" + carro + "/cuidados/" + item + "/feitos";

            mvc.perform(post(feitos).contentType(JSON).content("{}")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe quando foi feito"));
            mvc.perform(put(feitos + "/" + UUID.randomUUID()).contentType(JSON).content("{\"data\":\"2026-08-05\",\"valor\":-1}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O valor não pode ser negativo"));

            verifyNoInteractions(cuidadoService);
        }

        @Test
        void quilometragemERegistradaEApagada() throws Exception {
            mvc.perform(post("/v1/veiculos/" + carro + "/quilometragens").contentType(JSON).content("{\"km\":45000}"))
                    .andExpect(status().isNoContent());
            mvc.perform(delete("/v1/veiculos/" + carro + "/quilometragens/" + item)).andExpect(status().isNoContent());

            verify(cuidadoService).registrarQuilometragem(carro, 45000);
            verify(cuidadoService).apagarQuilometragem(carro, item);
        }

        @Test
        void dadosInvalidosDao400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/veiculos/" + carro + "/cuidados").contentType(JSON).content("{\"proximaData\":\"2027-05-15\"}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Escolha o tipo do cuidado"));
            mvc.perform(put("/v1/veiculos/" + carro + "/cuidados/" + item).contentType(JSON)
                            .content("{\"tipo\":\"REVISAO\",\"proximaKm\":0}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A próxima quilometragem precisa ser maior que zero"));
            mvc.perform(post("/v1/veiculos/" + carro + "/cuidados/" + item + "/feito").contentType(JSON)
                            .content("{\"proximaKm\":2000001}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A quilometragem pode ir até 2.000.000"));
            mvc.perform(post("/v1/veiculos/" + carro + "/quilometragens").contentType(JSON).content("{}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Informe a quilometragem"));

            verifyNoInteractions(cuidadoService);
        }

        @Test
        void quilometragemMenorDa400ComAMensagem() throws Exception {
            doThrow(new com.kowalski.casaapi.comum.RegraDeNegocioException("A quilometragem não pode ser menor"))
                    .when(cuidadoService).registrarQuilometragem(carro, 10);

            mvc.perform(post("/v1/veiculos/" + carro + "/quilometragens").contentType(JSON).content("{\"km\":10}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A quilometragem não pode ser menor"));
        }
    }

    @Nested
    class ErrosDaTela {
        @Test
        void registrarRecebeOErroEmJsonEResponde204() throws Exception {
            mvc.perform(post("/v1/erros-tela").contentType(JSON).content("""
                            {"mensagem":"TypeError: x","pilha":"a\\nb","componentes":null,"tela":"/","versao":"1.6.1","navegador":"Safari"}
                            """))
                    .andExpect(status().isNoContent());
            verify(erroDaTelaService).registrar(new com.kowalski.casaapi.errotela.ErroDaTelaInput(
                    "TypeError: x", "a\nb", null, "/", "1.6.1", "Safari"));
        }
    }

    @Nested
    class OrcamentoCartao {
        @Test
        void obterESalvarPelaPessoaEMes() throws Exception {
            when(orcamentoCartaoService.obter(1L, LocalDate.of(2026, 2, 1))).thenReturn(
                    new com.kowalski.casaapi.orcamento.OrcamentoCartaoResponse("2026-02", new BigDecimal("3000.00"), null, false, true));

            mvc.perform(get("/v1/orcamentos-cartao/2026/2").param("pessoaId", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valor").value(3000.0))
                    .andExpect(jsonPath("$.herdado").value(false))
                    .andExpect(jsonPath("$.doCadastro").value(true));

            mvc.perform(put("/v1/orcamentos-cartao/2026/2").param("pessoaId", "1").contentType(JSON).content("{\"valor\":10}"))
                    .andExpect(status().isOk());
            verify(orcamentoCartaoService).salvar(eq(1L), eq(LocalDate.of(2026, 2, 1)), any());
        }

        @Test
        void orcamentoDeOutraPessoaDa403() throws Exception {
            mvc.perform(get("/v1/orcamentos-cartao/2026/2").param("pessoaId", "2")).andExpect(status().isForbidden());
        }
    }

    @Nested
    class Geral {

        @Test
        void erroInesperadoDa500SemDetalhesInternos() throws Exception {
            when(veiculoService.listar()).thenThrow(new IllegalStateException("senha do banco: xyz"));

            mvc.perform(get("/v1/veiculos"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.mensagem").value("Erro inesperado. Tente novamente."));
        }

        @Test
        void metodoNaoSuportadoDa405() throws Exception {
            mvc.perform(patch("/v1/compras")).andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.mensagem").exists());
        }
    }

    @Nested
    class Crescimento {

        private final String crianca = "/v1/crescimento/criancas/" + UUID.randomUUID();
        private final LocalDate amanha = LocalDate.now(RelogioConfig.FUSO_DA_CASA).plusDays(1);

        @Test
        void familiaSemNomeDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/crescimento/familias").contentType(JSON).content("{\"nome\":\"  \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o nome da família"));
            verifyNoInteractions(familiaService);
        }

        @Test
        void familiaTiraOsEspacosDoNome() throws Exception {
            mvc.perform(post("/v1/crescimento/familias").contentType(JSON).content("{\"nome\":\" Família Silva \"}"))
                    .andExpect(status().isCreated());
            verify(familiaService).criar(new com.kowalski.casaapi.crescimento.familia.FamiliaDtos.NovaFamilia("Família Silva"));
        }

        @Test
        void membroSemPapelDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/crescimento/familias/" + UUID.randomUUID() + "/membros").contentType(JSON).content("{\"usuarioId\":2}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o usuário e o papel"));
            verifyNoInteractions(familiaService);
        }

        @Test
        void criancaNascidaAmanhaDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/crescimento/familias/" + UUID.randomUUID() + "/criancas").contentType(JSON)
                            .content("{\"nome\":\"Ana\",\"nascimento\":\"" + amanha + "\",\"sexo\":\"F\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A data de nascimento não pode ser no futuro"));
            verifyNoInteractions(criancaService);
        }

        @Test
        void criancaComPesoEmGramasDa400SemChamarOServico() throws Exception {
            mvc.perform(put(crianca).contentType(JSON)
                            .content("{\"nome\":\"Ana\",\"nascimento\":\"2026-04-15\",\"sexo\":\"F\",\"pesoNascerKg\":3250}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O peso ao nascer deve estar em kg, por exemplo 3,25"));
            verifyNoInteractions(criancaService);
        }

        @Test
        void vacinaNoFuturoDa400SemChamarOServico() throws Exception {
            mvc.perform(put(crianca + "/vacinas/bcg").contentType(JSON).content("{\"aplicadaEm\":\"" + amanha + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A data não pode ser no futuro"));
            verifyNoInteractions(vacinaService);
        }

        @Test
        void vacinaSemCorpoContinuaValendoHoje() throws Exception {
            mvc.perform(put(crianca + "/vacinas/bcg")).andExpect(status().isOk());
            verify(vacinaService).aplicar(any(), eq("bcg"), org.mockito.ArgumentMatchers.isNull());
        }

        @Test
        void vacinaExtraSemNomeDa400SemChamarOServico() throws Exception {
            mvc.perform(post(crianca + "/vacinas/extras").contentType(JSON).content("{\"nome\":\" \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o nome da vacina"));
            verifyNoInteractions(vacinaService);
        }

        @Test
        void marcoComAnotacaoLongaDa400SemChamarOServico() throws Exception {
            mvc.perform(put(crianca + "/marcos/sorriso-social").contentType(JSON).content("{\"nota\":\"" + "n".repeat(501) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A anotação pode ter até 500 caracteres"));
            verifyNoInteractions(marcoService);
        }

        @Test
        void marcoSemCorpoContinuaValendoHoje() throws Exception {
            mvc.perform(put(crianca + "/marcos/sorriso-social")).andExpect(status().isOk());
            verify(marcoService).marcar(any(), eq("sorriso-social"), org.mockito.ArgumentMatchers.isNull());
        }

        @Test
        void marcarAFaseInteiraDevolveOsMarcos() throws Exception {
            mvc.perform(post(crianca + "/marcos/fases/f3")).andExpect(status().isOk());
            verify(marcoService).marcarFase(any(), eq("f3"));
        }

        @Test
        void marcarAFaseQueNaoPassouDa400ComOMotivo() throws Exception {
            when(marcoService.marcarFase(any(), eq("f4")))
                    .thenThrow(new com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException("Só dá para marcar de uma vez uma fase que já passou"));

            mvc.perform(post(crianca + "/marcos/fases/f4"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Só dá para marcar de uma vez uma fase que já passou"));
        }

        @Test
        void marcarUmaFaseDesconhecidaDa404() throws Exception {
            when(marcoService.marcarFase(any(), eq("f99")))
                    .thenThrow(new com.kowalski.casaapi.crescimento.comum.NaoEncontradoException("Fase desconhecida: f99"));

            mvc.perform(post(crianca + "/marcos/fases/f99")).andExpect(status().isNotFound());
        }

        @Test
        void medicaoComPesoEmGramasDa400SemChamarOServico() throws Exception {
            mvc.perform(post(crianca + "/medicoes").contentType(JSON).content("{\"data\":\"2026-12-01\",\"pesoKg\":7350}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O peso deve estar em kg, por exemplo 7,35"));
            verifyNoInteractions(medicaoService);
        }

        @Test
        void medicaoDeAmanhaNaAlteracaoDa400SemChamarOServico() throws Exception {
            mvc.perform(put(crianca + "/medicoes/" + UUID.randomUUID()).contentType(JSON)
                            .content("{\"data\":\"" + amanha + "\",\"pesoKg\":7.35}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A data não pode ser no futuro"));
            verifyNoInteractions(medicaoService);
        }

        @Test
        void consultaEMarcadaComHoraERemarcada() throws Exception {
            var dados = new com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.ConsultaInput(amanha, java.time.LocalTime.of(14, 30), "UBS");
            String corpo = "{\"data\":\"" + amanha + "\",\"hora\":\"14:30\",\"profissional\":\" UBS \"}";
            UUID id = UUID.randomUUID();

            mvc.perform(post(crianca + "/consultas").contentType(JSON).content(corpo)).andExpect(status().isCreated());
            mvc.perform(put(crianca + "/consultas/" + id).contentType(JSON).content(corpo)).andExpect(status().isOk());
            mvc.perform(delete(crianca + "/consultas/" + id)).andExpect(status().isNoContent());

            verify(consultaService).marcar(any(), eq(dados));
            verify(consultaService).remarcar(any(), eq(id), eq(dados));
            verify(consultaService).desmarcar(any(), eq(id));
        }

        @Test
        void consultasAbertasSaemComDataEHora() throws Exception {
            when(consultaService.abertas(any())).thenReturn(List.of(new com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.ConsultaResponse(
                    UUID.randomUUID(), LocalDate.of(2027, 1, 10), java.time.LocalTime.of(14, 30), null, true, 18)));

            mvc.perform(get(crianca + "/consultas")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].data").value("2027-01-10"))
                    .andExpect(jsonPath("$[0].hora").value("14:30:00"))
                    .andExpect(jsonPath("$[0].retorno").value(true))
                    .andExpect(jsonPath("$[0].dias").value(18));
        }

        @Test
        void consultaNoPassadoDa400SemChamarOServico() throws Exception {
            mvc.perform(post(crianca + "/consultas").contentType(JSON).content("{\"data\":\"2020-01-01\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A consulta não pode ser marcada para uma data que já passou"));
            mvc.perform(put(crianca + "/consultas/" + UUID.randomUUID()).contentType(JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe a data"));
            verifyNoInteractions(consultaService);
        }

        @Test
        void perguntaEEscritaAlteradaEExcluida() throws Exception {
            var aberta = new com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.PerguntaInput("Pode viajar?", false);
            var feita = new com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.PerguntaInput("Pode viajar?", true);
            UUID id = UUID.randomUUID();

            mvc.perform(get(crianca + "/perguntas")).andExpect(status().isOk());
            mvc.perform(post(crianca + "/perguntas").contentType(JSON).content("{\"texto\":\" Pode viajar? \"}"))
                    .andExpect(status().isCreated());
            mvc.perform(put(crianca + "/perguntas/" + id).contentType(JSON).content("{\"texto\":\"Pode viajar?\",\"feita\":true}"))
                    .andExpect(status().isOk());
            mvc.perform(delete(crianca + "/perguntas/" + id)).andExpect(status().isNoContent());

            verify(perguntaService).listar(any());
            verify(perguntaService).criar(any(), eq(aberta));
            verify(perguntaService).alterar(any(), eq(id), eq(feita));
            verify(perguntaService).excluir(any(), eq(id));
        }

        @Test
        void perguntaVaziaOuLongaDa400SemChamarOServico() throws Exception {
            mvc.perform(post(crianca + "/perguntas").contentType(JSON).content("{\"texto\":\" \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Escreva a pergunta"));
            mvc.perform(put(crianca + "/perguntas/" + UUID.randomUUID()).contentType(JSON)
                            .content("{\"texto\":\"" + "p".repeat(301) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A pergunta pode ter até 300 caracteres"));
            verifyNoInteractions(perguntaService);
        }

        @Test
        void registroSemTipoDa400SemChamarOServico() throws Exception {
            mvc.perform(post(crianca + "/registros").contentType(JSON).content("{\"data\":\"2026-12-01\",\"texto\":\"Sorriu\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o tipo do registro"));
            verifyNoInteractions(registroService);
        }

        @Test
        void registroComTextoLongoNaAlteracaoDa400SemChamarOServico() throws Exception {
            mvc.perform(put(crianca + "/registros/" + UUID.randomUUID()).contentType(JSON)
                            .content("{\"data\":\"2026-12-01\",\"tipo\":\"MOMENTO\",\"texto\":\"" + "t".repeat(3001) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O texto pode ter até 3000 caracteres"));
            verifyNoInteractions(registroService);
        }

        @Test
        void linhaDoTempoComPaginaInvalidaDa400SemChamarOServico() throws Exception {
            mvc.perform(get(crianca + "/linha-do-tempo").param("pagina", "-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A página começa em 0"));
            mvc.perform(get(crianca + "/linha-do-tempo").param("tamanho", "0"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O tamanho da página vai de 1 a 100"));
            mvc.perform(get(crianca + "/linha-do-tempo").param("tamanho", "101"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O tamanho da página vai de 1 a 100"));
            verifyNoInteractions(registroService);
        }

        @Test
        void albumComNomeDoMomentoLongoDa400SemChamarOServico() throws Exception {
            mvc.perform(post(crianca + "/album/especiais").contentType(JSON).content("{\"albumTitulo\":\"" + "m".repeat(51) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O nome do momento pode ter até 50 caracteres"));
            verifyNoInteractions(albumService);
        }

        @Test
        void albumDeAmanhaDa400SemChamarOServico() throws Exception {
            mvc.perform(put(crianca + "/album/mes-3").contentType(JSON).content("{\"data\":\"" + amanha + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A data não pode ser no futuro"));
            verifyNoInteractions(albumService);
        }

        private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder envioDeExame() {
            return multipart(crianca + "/exames")
                    .file(new org.springframework.mock.web.MockMultipartFile("arquivo", "a.pdf", "application/pdf", "%PDF-1.4".getBytes()));
        }

        @Test
        void exameSemNomeDa400SemChamarOServico() throws Exception {
            mvc.perform(envioDeExame().param("titulo", "  ").param("data", "2026-12-01"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Dê um nome ao exame (ex.: Hemograma)"));
            verifyNoInteractions(exameService);
        }

        @Test
        void exameDeAmanhaDa400SemChamarOServico() throws Exception {
            mvc.perform(envioDeExame().param("titulo", "Hemograma").param("data", amanha.toString()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A data do exame não pode ser no futuro"));
            verifyNoInteractions(exameService);
        }

        @Test
        void exameComDataEmOutroFormatoDa400SemChamarOServico() throws Exception {
            mvc.perform(envioDeExame().param("titulo", "Hemograma").param("data", "01/12/2026"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Valor inválido para data: 01/12/2026"));
            verifyNoInteractions(exameService);
        }

        @Test
        void exameValidoChegaAoServicoSemOsEspacos() throws Exception {
            mvc.perform(envioDeExame().param("titulo", " Hemograma ").param("data", "2026-12-01").param("observacao", " Em jejum "))
                    .andExpect(status().isCreated());
            verify(exameService).enviar(any(), any(), eq("a.pdf"),
                    eq(new com.kowalski.casaapi.crescimento.exame.ExameDtos.ExameInput("Hemograma", LocalDate.of(2026, 12, 1), "Em jejum")));
        }

        @Test
        void exameComObservacaoLongaNaAlteracaoDa400SemChamarOServico() throws Exception {
            mvc.perform(put(crianca + "/exames/" + UUID.randomUUID()).contentType(JSON)
                            .content("{\"titulo\":\"Hemograma\",\"data\":\"2026-12-01\",\"observacao\":\"" + "o".repeat(1001) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("A observação pode ter até 1000 caracteres"));
            verifyNoInteractions(exameService);
        }
    }

    @Nested
    class Agenda {

        @Test
        void compromissoSemTituloDa400SemChamarOServico() throws Exception {
            mvc.perform(post("/v1/agenda/compromissos").contentType(JSON).content("{\"titulo\":\" \",\"data\":\"2026-12-20\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Informe o que é o compromisso"));
            verifyNoInteractions(minhaAgendaService);
        }

        @Test
        void compromissoComLocalLongoNaAlteracaoDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/agenda/compromissos/" + UUID.randomUUID()).contentType(JSON)
                            .content("{\"titulo\":\"Dentista\",\"data\":\"2026-12-20\",\"local\":\"" + "l".repeat(121) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("O local pode ter até 120 caracteres"));
            verifyNoInteractions(minhaAgendaService);
        }

        @Test
        void compromissoValidoChegaAoServicoSemOsEspacos() throws Exception {
            mvc.perform(post("/v1/agenda/compromissos").contentType(JSON)
                            .content("{\"titulo\":\" Dentista \",\"data\":\"2026-12-20\"}"))
                    .andExpect(status().isCreated());
            verify(minhaAgendaService).criar(new com.kowalski.casaapi.agenda.AgendaDtos.CompromissoInput(
                    "Dentista", LocalDate.of(2026, 12, 20), null, null, null, null));
        }

        @Test
        void pularUmaDataDa204EMandaAData() throws Exception {
            UUID aula = UUID.randomUUID();
            mvc.perform(delete("/v1/agenda/compromissos/" + aula + "/datas/2026-12-24")).andExpect(status().isNoContent());
            verify(minhaAgendaService).pularData(aula, LocalDate.of(2026, 12, 24));
        }

        @Test
        void pularUmaDataInvalidaDa400SemChamarOServico() throws Exception {
            mvc.perform(delete("/v1/agenda/compromissos/" + UUID.randomUUID() + "/datas/24-12-2026"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Valor inválido para data: 24-12-2026"));
            verifyNoInteractions(minhaAgendaService);
        }

        @Test
        void agendaSemPeriodoDa400SemChamarOServico() throws Exception {
            mvc.perform(get("/v1/agenda").param("de", "2026-12-01")).andExpect(status().isBadRequest());
            mvc.perform(get("/v1/agenda").param("ate", "2026-12-31")).andExpect(status().isBadRequest());
            verifyNoInteractions(minhaAgendaService);
        }

        @Test
        void configuracaoSemCorpoDa400SemChamarOServico() throws Exception {
            mvc.perform(put("/v1/agenda/configuracao").contentType(JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Dados inválidos na requisição"));
            verifyNoInteractions(minhaAgendaService);
        }
    }

    @Nested
    class CategoriasDoOrcamento {

        private static final UUID MERCADO = UUID.fromString("00000000-0000-0000-0000-0000000000d1");

        @Test
        void listaComOGrupo() throws Exception {
            when(categoriaService.listar()).thenReturn(List.of(
                    new CategoriaResponse(MERCADO, "Mercado", GrupoDeOrcamento.ESSENCIAL),
                    new CategoriaResponse(UUID.randomUUID(), "Viagem", null)));

            mvc.perform(get("/v1/categorias")).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(MERCADO.toString()))
                    .andExpect(jsonPath("$[0].nome").value("Mercado"))
                    .andExpect(jsonPath("$[0].grupo").value("ESSENCIAL"))
                    .andExpect(jsonPath("$[1].grupo").isEmpty());
        }

        @Test
        void semGrupoLimpaAClassificacao() throws Exception {
            when(categoriaService.classificar(MERCADO, null)).thenReturn(new CategoriaResponse(MERCADO, "Mercado", null));

            mvc.perform(put("/v1/categorias/" + MERCADO + "/grupo").contentType(JSON).content("{\"grupo\":null}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Mercado"));
            verify(categoriaService).classificar(MERCADO, null);
        }

        @Test
        void grupoDesconhecidoDa400() throws Exception {
            mvc.perform(put("/v1/categorias/" + MERCADO + "/grupo").contentType(JSON).content("{\"grupo\":\"LUXO\"}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(categoriaService);
        }

        @Test
        void categoriaInexistenteDa404() throws Exception {
            when(categoriaService.classificar(MERCADO, GrupoDeOrcamento.ESSENCIAL)).thenThrow(new RecursoNaoEncontradoException("nada"));

            mvc.perform(put("/v1/categorias/" + MERCADO + "/grupo").contentType(JSON).content("{\"grupo\":\"ESSENCIAL\"}"))
                    .andExpect(status().isNotFound());
        }
    }
}

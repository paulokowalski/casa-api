package com.kowalski.casaapi.api.v1.controller;

import com.kowalski.casaapi.comum.ApiExceptionHandler;
import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.conta.ContaController;
import com.kowalski.casaapi.conta.ContaService;
import com.kowalski.casaapi.fatura.FaturaController;
import com.kowalski.casaapi.fatura.FaturaService;
import com.kowalski.casaapi.orcamento.OrcamentoCartaoController;
import com.kowalski.casaapi.orcamento.OrcamentoCartaoService;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.renda.RendaController;
import com.kowalski.casaapi.renda.RendaService;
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
import org.springframework.test.web.servlet.RequestBuilder;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ContaController.class, FaturaController.class, RendaController.class, OrcamentoCartaoController.class})
@AutoConfigureMockMvc(addFilters = false)
@Import({UsuarioLogado.class, ApiExceptionHandler.class, RelogioConfig.class})
class AcessoDeOutraPessoaTest {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;
    private static final String ANA = String.valueOf(Login.ANA_ID);
    private static final String BRUNO = String.valueOf(Login.BRUNO_ID);
    private static final LocalDate NOVEMBRO = LocalDate.of(2026, 11, 1);

    @Autowired MockMvc mvc;

    @MockitoBean ContaService contaService;
    @MockitoBean FaturaService faturaService;
    @MockitoBean RendaService rendaService;
    @MockitoBean OrcamentoCartaoService orcamentoService;
    @MockitoBean PessoaService pessoaService;

    @AfterEach
    void sair() {
        Login.sair();
    }

    private static RequestBuilder contas(String pessoaId) {
        return get("/v1/contas").param("pessoaId", pessoaId);
    }

    private static RequestBuilder lancamentos(String pessoaId) {
        return get("/v1/contas/lancamentos").param("pessoaId", pessoaId).param("de", "2026-01").param("ate", "2026-03");
    }

    private static RequestBuilder salvarFatura(String pessoaId) {
        return put("/v1/faturas/2026/11").param("pessoaId", pessoaId).contentType(JSON)
                .content("{\"paga\":true,\"dataPagamento\":\"2026-11-10\"}");
    }

    private static RequestBuilder salvarRenda(String pessoaId) {
        return put("/v1/rendas/2026/11").param("pessoaId", pessoaId).contentType(JSON).content("{\"valor\":5000.00}");
    }

    private static RequestBuilder salvarOrcamento(String pessoaId) {
        return put("/v1/orcamentos-cartao/2026/11").param("pessoaId", pessoaId).contentType(JSON).content("{\"valor\":3000.00}");
    }

    @Nested
    class UsuarioComumComPessoaIdDeOutraPessoa {

        @BeforeEach
        void ana() {
            Login.comoAna();
        }

        @Test
        void naoListaContasDeOutraPessoa() throws Exception {
            mvc.perform(contas(BRUNO)).andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(contaService);
        }

        @Test
        void naoVeLancamentosDeOutraPessoa() throws Exception {
            mvc.perform(lancamentos(BRUNO)).andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(contaService);
        }

        @Test
        void naoGravaFaturaDeOutraPessoa() throws Exception {
            mvc.perform(salvarFatura(BRUNO)).andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(faturaService);
        }

        @Test
        void naoGravaRendaDeOutraPessoa() throws Exception {
            mvc.perform(salvarRenda(BRUNO)).andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(rendaService);
        }

        @Test
        void naoGravaOrcamentoDeOutraPessoa() throws Exception {
            mvc.perform(salvarOrcamento(BRUNO)).andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").exists());
            verifyNoInteractions(orcamentoService);
        }
    }

    @Nested
    class UsuarioComumComOProprioPessoaId {

        @BeforeEach
        void ana() {
            Login.comoAna();
        }

        @Test
        void listaAsPropriasContas() throws Exception {
            mvc.perform(contas(ANA)).andExpect(status().isOk());
            verify(contaService).listar(Login.ANA_ID);
        }

        @Test
        void veOsPropriosLancamentos() throws Exception {
            mvc.perform(lancamentos(ANA)).andExpect(status().isOk());
            verify(contaService).lancamentos(Login.ANA_ID, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 1));
        }

        @Test
        void gravaAPropriaFatura() throws Exception {
            mvc.perform(salvarFatura(ANA)).andExpect(status().isOk());
            verify(faturaService).salvar(eq(Login.ANA_ID), eq(NOVEMBRO), any());
        }

        @Test
        void gravaAPropriaRenda() throws Exception {
            mvc.perform(salvarRenda(ANA)).andExpect(status().isOk());
            verify(rendaService).salvar(eq(Login.ANA_ID), eq(NOVEMBRO), any());
        }

        @Test
        void gravaOProprioOrcamento() throws Exception {
            mvc.perform(salvarOrcamento(ANA)).andExpect(status().isOk());
            verify(orcamentoService).salvar(eq(Login.ANA_ID), eq(NOVEMBRO), any());
        }
    }

    @Nested
    class AdminComPessoaIdDeOutraPessoa {

        @BeforeEach
        void admin() {
            Login.comoAdmin();
        }

        @Test
        void listaContasDeOutraPessoa() throws Exception {
            mvc.perform(contas(BRUNO)).andExpect(status().isOk());
            verify(contaService).listar(Login.BRUNO_ID);
        }

        @Test
        void veLancamentosDeOutraPessoa() throws Exception {
            mvc.perform(lancamentos(BRUNO)).andExpect(status().isOk());
            verify(contaService).lancamentos(Login.BRUNO_ID, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 1));
        }

        @Test
        void gravaFaturaDeOutraPessoa() throws Exception {
            mvc.perform(salvarFatura(BRUNO)).andExpect(status().isOk());
            verify(faturaService).salvar(eq(Login.BRUNO_ID), eq(NOVEMBRO), any());
        }

        @Test
        void gravaRendaDeOutraPessoa() throws Exception {
            mvc.perform(salvarRenda(BRUNO)).andExpect(status().isOk());
            verify(rendaService).salvar(eq(Login.BRUNO_ID), eq(NOVEMBRO), any());
        }

        @Test
        void gravaOrcamentoDeOutraPessoa() throws Exception {
            mvc.perform(salvarOrcamento(BRUNO)).andExpect(status().isOk());
            verify(orcamentoService).salvar(eq(Login.BRUNO_ID), eq(NOVEMBRO), any());
        }
    }
}

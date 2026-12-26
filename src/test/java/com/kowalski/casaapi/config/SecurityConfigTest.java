package com.kowalski.casaapi.config;

import com.kowalski.casaapi.auth.AuthController;
import com.kowalski.casaapi.compra.CompraController;
import com.kowalski.casaapi.auth.AuthService;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.kowalski.casaapi.geracao.GeracaoController;
import com.kowalski.casaapi.pessoa.PessoaController;
import com.kowalski.casaapi.servidor.ServidorController;
import com.kowalski.casaapi.ventilacao.VentilacaoController;
import com.kowalski.casaapi.ventilacao.VentilacaoService;
import com.kowalski.casaapi.servidor.ServidorService;
import com.kowalski.casaapi.comum.ApiExceptionHandler;
import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.config.security.ErroSegurancaJson;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.compra.CompraService;
import com.kowalski.casaapi.geracao.GeracaoService;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.config.security.JwtConfig;
import com.kowalski.casaapi.config.security.PessoaJwtConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CompraController.class, PessoaController.class, GeracaoController.class, com.kowalski.casaapi.geracao.RetornoDoSolarController.class, AuthController.class,
        ServidorController.class, VentilacaoController.class,
        com.kowalski.casaapi.arcondicionado.ArCondicionadoController.class,
        com.kowalski.casaapi.passagens.PassagensController.class,
        com.kowalski.casaapi.precos.PrecosController.class,
        com.kowalski.casaapi.veiculo.VeiculoController.class,
        com.kowalski.casaapi.veiculo.CuidadoController.class,
        com.kowalski.casaapi.errotela.ErroDaTelaController.class,
        com.kowalski.casaapi.crescimento.exame.ExameController.class,
        com.kowalski.casaapi.crescimento.marco.MarcoController.class,
        com.kowalski.casaapi.compra.CartaoController.class,
        com.kowalski.casaapi.categoria.CategoriaController.class,
        com.kowalski.casaapi.fatura.FaturaController.class,
        com.kowalski.casaapi.pihole.PiholeController.class,
        com.kowalski.casaapi.agenda.MinhaAgendaController.class,
        com.kowalski.casaapi.geracao.TarifaEnergiaController.class})
@Import({RelogioConfig.class, SecurityConfig.class, JwtConfig.class, PessoaJwtConverter.class, ApiKeyAuthFilter.class,
        UsuarioLogado.class, ApiExceptionHandler.class, ErroSegurancaJson.class, AuthService.class})
@TestPropertySource(properties = {
        "auth.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres",
        "api.key=chave-integracao"
})
class SecurityConfigTest {

    private static final String COMPRAS_DA_ANA = "/v1/compras/parcelas/2026/11?pessoa=ANA";

    @Autowired MockMvc mvc;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired PasswordEncoder passwordEncoder;

    @MockitoBean CompraService compraService;
    @MockitoBean com.kowalski.casaapi.compra.CartaoService cartaoService;
    @MockitoBean com.kowalski.casaapi.categoria.CategoriaService categoriaService;
    @MockitoBean com.kowalski.casaapi.fatura.FaturaService faturaService;
    @MockitoBean PessoaService pessoaService;
    @MockitoBean GeracaoService geracaoService;
    @MockitoBean com.kowalski.casaapi.geracao.TarifaEnergiaService tarifaEnergiaService;
    @MockitoBean com.kowalski.casaapi.geracao.RetornoDoSolarService retornoDoSolarService;
    @MockitoBean com.kowalski.casaapi.errotela.ErroDaTelaService erroDaTelaService;
    @MockitoBean ServidorService servidorService;
    @MockitoBean com.kowalski.casaapi.servidor.ProcessosService processosService;
    @MockitoBean VentilacaoService ventilacaoService;
    @MockitoBean com.kowalski.casaapi.arcondicionado.ArCondicionadoService arCondicionadoService;
    @MockitoBean com.kowalski.casaapi.arcondicionado.ControleDoAr controleDoAr;
    @MockitoBean com.kowalski.casaapi.arcondicionado.ProgramacaoDoAr programacaoDoAr;
    @MockitoBean com.kowalski.casaapi.pihole.PiholeService piholeService;
    @MockitoBean com.kowalski.casaapi.agenda.MinhaAgendaService minhaAgendaService;
    @MockitoBean com.kowalski.casaapi.passagens.PassagensService passagensService;
    @MockitoBean com.kowalski.casaapi.passagens.RotasPassagemService rotasPassagemService;
    @MockitoBean com.kowalski.casaapi.passagens.ComprasDePassagemService comprasDePassagemService;
    @MockitoBean com.kowalski.casaapi.precos.PrecosService precosService;
    @MockitoBean com.kowalski.casaapi.precos.ComprasDeProdutoService comprasDeProdutoService;
    @MockitoBean com.kowalski.casaapi.veiculo.VeiculoService veiculoService;
    @MockitoBean com.kowalski.casaapi.veiculo.CuidadoService cuidadoService;
    @MockitoBean com.kowalski.casaapi.crescimento.exame.ExameService exameService;
    @MockitoBean com.kowalski.casaapi.crescimento.marco.MarcoService marcoService;

    @BeforeEach
    void pessoas() {
        when(pessoaService.porId(1L)).thenReturn(Optional.of(pessoa(1L, "Ana", Papel.USUARIO, true)));
        when(pessoaService.porId(2L)).thenReturn(Optional.of(pessoa(2L, "Bruno", Papel.USUARIO, true)));
        when(pessoaService.porId(3L)).thenReturn(Optional.of(pessoa(3L, "Admin", Papel.ADMIN, true)));
        when(pessoaService.porId(4L)).thenReturn(Optional.of(pessoa(4L, "Inativo", Papel.USUARIO, false)));
    }

    @Test
    void trocarASenhaEncerraOTokenAntigoEONovoFunciona() throws Exception {
        String rota = "/v1/auth/senha";
        Pessoa ana = pessoa(1L, "Ana", Papel.USUARIO, true);
        com(ana, "email", "ana@exemplo.com");
        com(ana, "senhaHash", passwordEncoder.encode("senha-certa"));
        when(pessoaService.porId(1L)).thenReturn(Optional.of(ana));
        when(pessoaService.paraAlterar(1L)).thenReturn(Optional.of(ana));
        String certo = "{\"senhaAtual\":\"senha-certa\",\"novaSenha\":\"senha-nova-1\"}";

        mvc.perform(post(rota).contentType(MediaType.APPLICATION_JSON).content(certo)).andExpect(status().isUnauthorized());
        mvc.perform(post(rota).header("Authorization", bearer(1L)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"novaSenha\":\"senha-nova-1\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Informe a senha atual"));
        mvc.perform(post(rota).header("Authorization", bearer(1L)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"senha-certa\",\"novaSenha\":\"\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("Informe a nova senha"));
        mvc.perform(post(rota).header("Authorization", bearer(1L)).contentType(MediaType.APPLICATION_JSON)
                .content(certo.replace("senha-certa", "e".repeat(128))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem").value("A senha atual não confere."));
        mvc.perform(post(rota).header("Authorization", bearer(1L)).contentType(MediaType.APPLICATION_JSON)
                .content(certo.replace("senha-certa", "e".repeat(129))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A senha atual pode ter até 128 caracteres"));

        String resposta = mvc.perform(post(rota).header("Authorization", bearer(1L)).contentType(MediaType.APPLICATION_JSON)
                .content(certo)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        mvc.perform(get("/v1/auth/me").header("Authorization", bearer(1L))).andExpect(status().isUnauthorized());
        String novo = resposta.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
        mvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + novo)).andExpect(status().isOk());
    }

    @Test
    void loginPelaApiDevolveTokenQueFunciona() throws Exception {
        Pessoa ana = pessoa(1L, "Ana", Papel.USUARIO, true);
        com(ana, "senhaHash", passwordEncoder.encode("senha-certa"));
        when(pessoaService.porEmail("ANA@EXEMPLO.COM")).thenReturn(Optional.of(ana));
        when(pessoaService.porId(1L)).thenReturn(Optional.of(ana));

        mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ana@exemplo.com\",\"senha\":\"errada\"}"))
                .andExpect(status().isUnauthorized());

        String resposta = mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"senha\":\"senha-certa\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(resposta, "$.token");

        mvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.nome").value("Ana"));
    }

    @Test
    void semTokenResponde401ComMensagem() throws Exception {
        mvc.perform(get(COMPRAS_DA_ANA)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Faça login para continuar."));
    }

    @Test
    void tokenInvalidoResponde401() throws Exception {
        mvc.perform(get(COMPRAS_DA_ANA).header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    void semPermissaoResponde403ComMensagem() throws Exception {
        mvc.perform(delete("/v1/pessoas/2").header("Authorization", bearer(1L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("Você não tem permissão para esta ação."));
    }

    @Test
    void qualquerPessoaLogadaListaCompras() throws Exception {
        mvc.perform(get("/v1/compras").header("Authorization", bearer(1L))).andExpect(status().isOk());
        verify(compraService).buscarTodos(null, null);
    }

    @Test
    void pessoaVeAsPropriasCompras() throws Exception {
        mvc.perform(get(COMPRAS_DA_ANA).header("Authorization", bearer(1L))).andExpect(status().isOk());
        verify(compraService).buscarPorMesENome("2026", "11", "ANA", "TODOS", "TODOS");
    }

    @Test
    void pessoaNaoVeComprasDeOutra() throws Exception {
        mvc.perform(get(COMPRAS_DA_ANA).header("Authorization", bearer(2L))).andExpect(status().isForbidden());
        verify(compraService, never()).buscarPorMesENome(any(), any(), any(), any(), any());
    }

    @Test
    void adminVeComprasDeQualquerPessoa() throws Exception {
        mvc.perform(get(COMPRAS_DA_ANA).header("Authorization", bearer(3L))).andExpect(status().isOk());
        verify(compraService).buscarPorMesENome(eq("2026"), eq("11"), eq("ANA"), any(), any());
    }

    @Test
    void pessoaDesativadaPerdeOAcessoNaHora() throws Exception {
        mvc.perform(get(COMPRAS_DA_ANA).header("Authorization", bearer(4L))).andExpect(status().isUnauthorized());
    }

    @Test
    void soPessoaLogadaPulaDataDaAgenda() throws Exception {
        UUID aula = UUID.randomUUID();
        String rota = "/v1/agenda/compromissos/" + aula + "/datas/2026-12-24";
        mvc.perform(delete(rota)).andExpect(status().isUnauthorized());
        verify(minhaAgendaService, never()).pularData(any(), any());
        mvc.perform(delete(rota).header("Authorization", bearer(1L))).andExpect(status().isNoContent());
        verify(minhaAgendaService).pularData(aula, LocalDate.of(2026, 12, 24));
    }

    @Test
    void soAdminVeASaudeDaGeracaoSolar() throws Exception {
        mvc.perform(get(GeracaoController.CAMINHO + "/saude")).andExpect(status().isUnauthorized());
        mvc.perform(get(GeracaoController.CAMINHO + "/saude").header("X-API-KEY", "chave-integracao"))
                .andExpect(status().isForbidden());
        mvc.perform(get(GeracaoController.CAMINHO + "/saude").header("Authorization", bearer(1L)))
                .andExpect(status().isForbidden());
        mvc.perform(get(GeracaoController.CAMINHO + "/saude").header("Authorization", bearer(3L)))
                .andExpect(status().isOk());
    }

    @Test
    void soAdminVeEGravaOSistemaEORetornoDaGeracaoSolar() throws Exception {
        String corpo = "{\"custo\":25000}";
        for (String rota : new String[]{GeracaoController.CAMINHO + "/sistema", GeracaoController.CAMINHO + "/retorno?ano=2026&mes=12"}) {
            mvc.perform(get(rota)).andExpect(status().isUnauthorized());
            mvc.perform(get(rota).header("Authorization", bearer(1L))).andExpect(status().isForbidden());
            mvc.perform(get(rota).header("Authorization", bearer(3L))).andExpect(status().isOk());
        }
        mvc.perform(put(GeracaoController.CAMINHO + "/sistema").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(GeracaoController.CAMINHO + "/sistema").contentType(MediaType.APPLICATION_JSON).content(corpo)
                .header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(put(GeracaoController.CAMINHO + "/sistema").contentType(MediaType.APPLICATION_JSON).content(corpo)
                .header("Authorization", bearer(3L))).andExpect(status().isOk());
    }

    @Test
    void soAdminImportaORelatorioAnualDaGeracaoSolar() throws Exception {
        String relatorio = "{\"ano\":\"2024\",\"1\":\"100.50\"}";
        mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(MediaType.APPLICATION_JSON).content(relatorio))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(MediaType.APPLICATION_JSON).content(relatorio)
                        .header("X-API-KEY", "chave-integracao"))
                .andExpect(status().isForbidden());
        mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(MediaType.APPLICATION_JSON).content(relatorio)
                        .header("Authorization", bearer(1L)))
                .andExpect(status().isForbidden());
        mvc.perform(post(GeracaoController.CAMINHO_RELATORIO_ANUAL).contentType(MediaType.APPLICATION_JSON).content(relatorio)
                        .header("Authorization", bearer(3L)))
                .andExpect(status().isOk());
        verify(geracaoService).importarRelatorioAnual(any());
    }

    @Test
    void soAdminVeAGeracaoSolar() throws Exception {
        for (String rota : new String[]{"/v1/geracao-solar?data=2025-01-02", "/v1/geracao-solar/2025/1", "/v1/geracao-solar/2025"}) {
            mvc.perform(get(rota)).andExpect(status().isUnauthorized());
            mvc.perform(get(rota).header("Authorization", bearer(1L))).andExpect(status().isForbidden());
            mvc.perform(get(rota).header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        }
        mvc.perform(get("/v1/geracao-solar/2025").header("Authorization", bearer(3L))).andExpect(status().isOk());
        verify(geracaoService).doAno(2025);
    }

    @Test
    void soAdminVeEGravaATarifaDeEnergia() throws Exception {
        String rota = "/v1/geracao-solar/tarifa";
        String corpo = "{\"reaisPorKwh\":0.95}";
        mvc.perform(get(rota).header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(put(rota).contentType(MediaType.APPLICATION_JSON).content(corpo).header("Authorization", bearer(1L)))
                .andExpect(status().isForbidden());
        mvc.perform(get(rota).header("Authorization", bearer(3L))).andExpect(status().isOk());
        mvc.perform(put(rota).contentType(MediaType.APPLICATION_JSON).content(corpo).header("Authorization", bearer(3L)))
                .andExpect(status().isOk());
        verify(tarifaEnergiaService).doUsuario();
        verify(tarifaEnergiaService).salvar(new com.kowalski.casaapi.geracao.TarifaEnergiaService.TarifaEnergia(
                new java.math.BigDecimal("0.95")));
        verify(geracaoService, never()).doAno(org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void qualquerPessoaLogadaRegistraErroDaTela() throws Exception {
        String erro = "{\"mensagem\":\"TypeError: x\",\"tela\":\"/\"}";
        mvc.perform(post("/v1/erros-tela").contentType(MediaType.APPLICATION_JSON).content(erro))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/erros-tela").header("X-API-KEY", "chave-integracao")
                .contentType(MediaType.APPLICATION_JSON).content(erro)).andExpect(status().isForbidden());
        mvc.perform(post("/v1/erros-tela").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(erro)).andExpect(status().isNoContent());
        verify(erroDaTelaService).registrar(any());
    }

    @Test
    void soAdminCadastraPessoas() throws Exception {
        String corpo = "{\"nome\":\"Nova\",\"email\":\"nova@exemplo.com\"}";
        mvc.perform(post("/v1/pessoas").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isForbidden());
        mvc.perform(delete("/v1/pessoas/2").header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(post("/v1/pessoas").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isCreated());
    }

    @Test
    void soAdminCadastraCartoes() throws Exception {
        String corpo = "{\"nome\":\"NUBANK\",\"diaVencimento\":10}";
        mvc.perform(get("/v1/cartoes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/cartoes").header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(post("/v1/cartoes").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isForbidden());
        mvc.perform(delete("/v1/cartoes/" + java.util.UUID.randomUUID()).header("Authorization", bearer(1L)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/v1/cartoes/" + java.util.UUID.randomUUID() + "/faturas").header("Authorization", bearer(1L)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/v1/cartoes/" + java.util.UUID.randomUUID() + "/faturas/2026/11").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"paga\":true}")).andExpect(status().isForbidden());
        mvc.perform(get("/v1/cartoes/faturas-em-aberto")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/cartoes/faturas-em-aberto").header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/cartoes/faturas-em-aberto").header("Authorization", bearer(3L))).andExpect(status().isOk());
        verify(cartaoService).faturasEmAberto();
        mvc.perform(get("/v1/cartoes").header("Authorization", bearer(3L))).andExpect(status().isOk());
        mvc.perform(get("/v1/cartoes/" + java.util.UUID.randomUUID() + "/faturas").header("Authorization", bearer(3L)))
                .andExpect(status().isOk());
        mvc.perform(post("/v1/cartoes").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isCreated());
        verify(cartaoService).listar();
        java.util.UUID id = java.util.UUID.randomUUID();
        mvc.perform(put("/v1/cartoes/" + id + "/faturas/2026/11").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"paga\":true}")).andExpect(status().isOk());
        verify(cartaoService).marcarFatura(org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.eq(java.time.LocalDate.of(2026, 11, 1)), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void todosLeemAsCategoriasMasSoAdminClassifica() throws Exception {
        java.util.UUID id = java.util.UUID.randomUUID();
        String grupo = "/v1/categorias/" + id + "/grupo";
        String corpo = "{\"grupo\":\"ESSENCIAL\"}";
        mvc.perform(get("/v1/categorias")).andExpect(status().isUnauthorized());
        mvc.perform(put(grupo).contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isUnauthorized());

        mvc.perform(get("/v1/categorias").header("Authorization", bearer(1L))).andExpect(status().isOk());
        mvc.perform(put(grupo).header("Authorization", bearer(1L)).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isForbidden());
        verify(categoriaService, never()).classificar(any(), any());

        mvc.perform(put(grupo).header("Authorization", bearer(3L)).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isOk());
        verify(categoriaService).classificar(id, com.kowalski.casaapi.categoria.GrupoDeOrcamento.ESSENCIAL);
    }

    @Test
    void usuarioComumListaEMarcaFaturasMasSoComLogin() throws Exception {
        String lista = "/v1/faturas?pessoaId=1&de=2026-11&ate=2026-11";
        String marcacao = "/v1/faturas/2026/11/cartoes/" + java.util.UUID.randomUUID();
        mvc.perform(get(lista)).andExpect(status().isUnauthorized());
        mvc.perform(put(marcacao).contentType(MediaType.APPLICATION_JSON).content("{\"paga\":true}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(lista).header("Authorization", bearer(1L))).andExpect(status().isOk());
        mvc.perform(put(marcacao).header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"paga\":true}")).andExpect(status().isOk());
    }

    @Test
    void soAdminVeOMonitoramentoDoServidor() throws Exception {
        for (String rota : new String[]{"/v1/servidor/agora", "/v1/servidor/dia", "/v1/servidor/dias",
                "/v1/servidor/processos", "/v1/servidor/discos/previsao"}) {
            mvc.perform(get(rota)).andExpect(status().isUnauthorized());
            mvc.perform(get(rota).header("Authorization", bearer(1L))).andExpect(status().isForbidden());
            mvc.perform(get(rota).header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
            mvc.perform(get(rota).header("Authorization", bearer(3L))).andExpect(status().isOk());
        }
        verify(servidorService).agora();
        verify(processosService).agora();
    }

    @Test
    void soAdminVeEControlaOPihole() throws Exception {
        String rota = "/v1/servidor/pihole/resumo";
        mvc.perform(get(rota)).andExpect(status().isUnauthorized());
        mvc.perform(get(rota).header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(get(rota).header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        mvc.perform(get(rota).header("Authorization", bearer(3L))).andExpect(status().isOk());

        String corpo = "{\"ligado\":false}";
        mvc.perform(put("/v1/servidor/pihole/bloqueio").contentType(MediaType.APPLICATION_JSON).content(corpo)
                .header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(put("/v1/servidor/pihole/bloqueio").contentType(MediaType.APPLICATION_JSON).content(corpo)
                .header("Authorization", bearer(3L))).andExpect(status().isOk());
        verify(piholeService).resumo();
        verify(piholeService).alterarBloqueio(new com.kowalski.casaapi.pihole.PiholeDtos.PedidoBloqueio(false, null));
    }

    @Test
    void qualquerPessoaLogadaListaPessoas() throws Exception {
        mvc.perform(get("/v1/pessoas").header("Authorization", bearer(1L))).andExpect(status().isOk());
    }

    @Test
    void chaveDeIntegracaoNaoLeDados() throws Exception {
        mvc.perform(get("/v1/geracao-solar").param("data", "2025-01-02").header("X-API-KEY", "chave-integracao"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/v1/geracao-solar").header("X-API-KEY", "chave-integracao")
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        mvc.perform(get(COMPRAS_DA_ANA).header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        mvc.perform(get("/v1/pessoas").header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
    }

    @Test
    void chaveDeIntegracaoSoGravaAVentilacao() throws Exception {
        String leitura = "{\"tomada\":\"on\"}";
        mvc.perform(post("/v1/servidor/ventilacao").header("X-API-KEY", "chave-integracao")
                .contentType(MediaType.APPLICATION_JSON).content(leitura)).andExpect(status().isNoContent());
        mvc.perform(get("/v1/servidor/ventilacao").header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        mvc.perform(get("/v1/servidor/ventilacao/dia").header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        mvc.perform(post("/v1/servidor/ventilacao").contentType(MediaType.APPLICATION_JSON).content(leitura))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/servidor/ventilacao").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(leitura)).andExpect(status().isForbidden());
        mvc.perform(get("/v1/servidor/ventilacao").header("Authorization", bearer(3L))).andExpect(status().isOk());
    }

    @Test
    void chaveDeIntegracaoSoGravaOArCondicionado() throws Exception {
        String envio = "{\"aparelhos\":[{\"aparelho\":\"climate.quarto\",\"modo\":\"cool\"}]}";
        mvc.perform(post("/v1/ar-condicionado").header("X-API-KEY", "chave-integracao")
                .contentType(MediaType.APPLICATION_JSON).content(envio)).andExpect(status().isNoContent());
        for (String leitura : new String[]{"/v1/ar-condicionado", "/v1/ar-condicionado/dia", "/v1/ar-condicionado/dias",
                "/v1/ar-condicionado/horas", "/v1/ar-condicionado/sol"}) {
            mvc.perform(get(leitura).header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
            mvc.perform(get(leitura).header("Authorization", bearer(1L))).andExpect(status().isForbidden());
            mvc.perform(get(leitura)).andExpect(status().isUnauthorized());
            mvc.perform(get(leitura).header("Authorization", bearer(3L))).andExpect(status().isOk());
        }
        mvc.perform(post("/v1/ar-condicionado").contentType(MediaType.APPLICATION_JSON).content(envio))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/ar-condicionado").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(envio)).andExpect(status().isForbidden());
        mvc.perform(post("/v1/ar-condicionado").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(envio)).andExpect(status().isNoContent());
        String etiqueta = "{\"aparelho\":\"climate.quarto\",\"watts\":1500}";
        mvc.perform(put("/v1/ar-condicionado/potencia-nominal").header("X-API-KEY", "chave-integracao")
                .contentType(MediaType.APPLICATION_JSON).content(etiqueta)).andExpect(status().isForbidden());
        mvc.perform(put("/v1/ar-condicionado/potencia-nominal").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(etiqueta)).andExpect(status().isForbidden());
        mvc.perform(put("/v1/ar-condicionado/potencia-nominal").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(etiqueta)).andExpect(status().isNoContent());
        String horas = "{\"aparelho\":\"climate.quarto\",\"horas\":4}";
        for (String programacao : new String[]{"/v1/ar-condicionado/desligar-em", "/v1/ar-condicionado/limite-ligado"}) {
            mvc.perform(put(programacao).header("X-API-KEY", "chave-integracao")
                    .contentType(MediaType.APPLICATION_JSON).content(horas)).andExpect(status().isForbidden());
            mvc.perform(put(programacao).contentType(MediaType.APPLICATION_JSON).content(horas))
                    .andExpect(status().isUnauthorized());
            mvc.perform(put(programacao).header("Authorization", bearer(1L))
                    .contentType(MediaType.APPLICATION_JSON).content(horas)).andExpect(status().isForbidden());
            mvc.perform(put(programacao).header("Authorization", bearer(3L))
                    .contentType(MediaType.APPLICATION_JSON).content(horas)).andExpect(status().isNoContent());
        }
        String comando = "{\"aparelho\":\"climate.quarto\",\"acao\":\"LIGAR\"}";
        mvc.perform(post("/v1/ar-condicionado/comando").header("X-API-KEY", "chave-integracao")
                .contentType(MediaType.APPLICATION_JSON).content(comando)).andExpect(status().isForbidden());
        mvc.perform(post("/v1/ar-condicionado/comando").contentType(MediaType.APPLICATION_JSON).content(comando))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/ar-condicionado/comando").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(comando)).andExpect(status().isForbidden());
        mvc.perform(post("/v1/ar-condicionado/comando").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(comando)).andExpect(status().isNoContent());
    }

    @Test
    void chaveErradaNaoAutentica() throws Exception {
        mvc.perform(post("/v1/servidor/ventilacao").header("X-API-KEY", "errada")
                .contentType(MediaType.APPLICATION_JSON).content("{\"tomada\":\"on\"}")).andExpect(status().isUnauthorized());
    }

    private String bearer(long pessoaId) {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(pessoaId)).issuedAt(agora).expiresAt(agora.plusSeconds(600)).build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static Pessoa pessoa(long id, String nome, Papel papel, boolean ativo) {
        Pessoa p = new Pessoa();
        com(p, "id", id);
        com(p, "nome", nome);
        com(p, "email", nome.toLowerCase() + "@exemplo.com");
        p.definirPapel(papel);
        if (ativo) p.ativar(); else p.desativar();
        com(p, "senhaHash", "hash");
        return p;
    }

    @Test
    void documentacaoSwaggerFicaDesligadaPorPadrao() throws Exception {
        for (String rota : new String[]{"/v3/api-docs", "/swagger-ui.html", "/swagger-ui/index.html"}) {
            int status = mvc.perform(get(rota)).andReturn().getResponse().getStatus();
            assertThat(status).as(rota).isEqualTo(404);
        }
    }

    @Test
    void marcarAFaseInteiraExigeLogin() throws Exception {
        String rota = "/v1/crescimento/criancas/" + java.util.UUID.randomUUID() + "/marcos/fases/f3";
        mvc.perform(post(rota)).andExpect(status().isUnauthorized());
        mvc.perform(post(rota).header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
    }

    @Test
    void arquivoDoExameExigeLogin() throws Exception {
        String rota = "/v1/crescimento/criancas/" + java.util.UUID.randomUUID() + "/exames/" + java.util.UUID.randomUUID() + "/arquivo";
        mvc.perform(get(rota)).andExpect(status().isUnauthorized());
        mvc.perform(get(rota).header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        mvc.perform(get(rota + "?v=ORIGINAL&exp=9999999999&sig=x")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/crescimento/criancas/" + java.util.UUID.randomUUID() + "/exames")).andExpect(status().isUnauthorized());
    }

    @Test
    void soAdminCuidaDosCarros() throws Exception {
        String carro = "/v1/veiculos/" + java.util.UUID.randomUUID();
        String cuidado = carro + "/cuidados/" + java.util.UUID.randomUUID();
        String ipva = "{\"tipo\":\"IPVA\",\"proximaData\":\"2027-01-10\"}";
        String feito = "{\"data\":\"2026-01-10\"}";
        var pedidos = java.util.List.<java.util.function.Supplier<org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder>>of(
                () -> post(carro + "/cuidados").contentType(MediaType.APPLICATION_JSON).content(ipva),
                () -> put(cuidado).contentType(MediaType.APPLICATION_JSON).content(ipva),
                () -> post(cuidado + "/feito").contentType(MediaType.APPLICATION_JSON).content("{}"),
                () -> delete(cuidado),
                () -> post(cuidado + "/feitos").contentType(MediaType.APPLICATION_JSON).content(feito),
                () -> put(cuidado + "/feitos/" + java.util.UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(feito),
                () -> delete(cuidado + "/feitos/" + java.util.UUID.randomUUID()),
                () -> post(carro + "/quilometragens").contentType(MediaType.APPLICATION_JSON).content("{\"km\":45000}"),
                () -> delete(carro + "/quilometragens/" + java.util.UUID.randomUUID()));

        for (var pedido : pedidos) {
            mvc.perform(pedido.get()).andExpect(status().isUnauthorized());
            mvc.perform(pedido.get().header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        }
        org.mockito.Mockito.verifyNoInteractions(cuidadoService);
        for (var pedido : pedidos) {
            mvc.perform(pedido.get().header("Authorization", bearer(3L))).andExpect(status().isNoContent());
        }
    }

    @Test
    void soAdminVeEAlteraOsVeiculos() throws Exception {
        String carro = "{\"apelido\":\"Carro\",\"codigoFipe\":\"005329-5\",\"anoModelo\":\"2011-3\"}";
        String id = "/v1/veiculos/" + java.util.UUID.randomUUID();
        mvc.perform(get("/v1/veiculos").header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/veiculos").header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());
        mvc.perform(post("/v1/veiculos").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(carro)).andExpect(status().is2xxSuccessful());
        mvc.perform(put(id).header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(carro)).andExpect(status().is2xxSuccessful());
        mvc.perform(delete(id).header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());
        mvc.perform(get("/v1/veiculos/fipe/marcas").header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());

        mvc.perform(post("/v1/veiculos").header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(carro)).andExpect(status().isForbidden());
        mvc.perform(put(id).header("Authorization", bearer(1L))
                .contentType(MediaType.APPLICATION_JSON).content(carro)).andExpect(status().isForbidden());
        mvc.perform(delete(id).header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/veiculos/fipe/marcas").header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/veiculos")).andExpect(status().isUnauthorized());
        org.mockito.Mockito.verify(veiculoService, org.mockito.Mockito.times(1)).remover(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void precosSoParaAdmin() throws Exception {
        String produto = "{\"nome\":\"Teste\",\"termoBusca\":\"teste\"}";
        String ativo = "{\"ativo\":false}";
        String palavra = "{\"palavra\":\"vitrine\"}";
        mvc.perform(get("/v1/precos").header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());
        mvc.perform(post("/v1/precos/produtos").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(produto)).andExpect(status().is2xxSuccessful());
        mvc.perform(put("/v1/precos/produtos/1").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(produto)).andExpect(status().is2xxSuccessful());
        mvc.perform(delete("/v1/precos/produtos/1").header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());

        mvc.perform(put("/v1/precos/produtos/1/ativo").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(ativo)).andExpect(status().is2xxSuccessful());
        mvc.perform(get("/v1/precos/produtos/1/palavras-do-anuncio").param("titulo", "x").header("Authorization", bearer(3L)))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(post("/v1/precos/produtos/1/palavras-proibidas").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(palavra)).andExpect(status().is2xxSuccessful());

        for (var cabecalho : java.util.List.of(new String[]{"Authorization", bearer(1L)},
                new String[]{"X-API-KEY", "chave-integracao"})) {
            mvc.perform(get("/v1/precos").header(cabecalho[0], cabecalho[1])).andExpect(status().isForbidden());
            mvc.perform(post("/v1/precos/produtos").header(cabecalho[0], cabecalho[1])
                    .contentType(MediaType.APPLICATION_JSON).content(produto)).andExpect(status().isForbidden());
            mvc.perform(put("/v1/precos/produtos/1/ativo").header(cabecalho[0], cabecalho[1])
                    .contentType(MediaType.APPLICATION_JSON).content(ativo)).andExpect(status().isForbidden());
            mvc.perform(get("/v1/precos/produtos/1/palavras-do-anuncio").param("titulo", "x").header(cabecalho[0], cabecalho[1]))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/v1/precos/produtos/1/palavras-proibidas").header(cabecalho[0], cabecalho[1])
                    .contentType(MediaType.APPLICATION_JSON).content(palavra)).andExpect(status().isForbidden());
            mvc.perform(delete("/v1/precos/produtos/1").header(cabecalho[0], cabecalho[1])).andExpect(status().isForbidden());
        }
        mvc.perform(get("/v1/precos")).andExpect(status().isUnauthorized());
        mvc.perform(put("/v1/precos/produtos/1/ativo").contentType(MediaType.APPLICATION_JSON).content(ativo))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/precos/produtos/1/palavras-do-anuncio").param("titulo", "x")).andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/precos/produtos/1/palavras-proibidas").contentType(MediaType.APPLICATION_JSON).content(palavra))
                .andExpect(status().isUnauthorized());
        org.mockito.Mockito.verify(precosService, org.mockito.Mockito.times(1)).remover(org.mockito.ArgumentMatchers.anyLong());
    }

    private static java.util.List<org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder> pedidosDeCompras() {
        String compra = "{\"origem\":\"FOR\",\"destino\":\"GRU\",\"ida\":\"2027-03-10\",\"valorPago\":10}";
        String nova = "{\"rotaId\":7,\"compra\":" + compra + "}";
        return java.util.List.of(get("/v1/passagens/compras"),
                post("/v1/passagens/compras").contentType(MediaType.APPLICATION_JSON).content(nova),
                put("/v1/passagens/compras/1").contentType(MediaType.APPLICATION_JSON).content(compra),
                delete("/v1/passagens/compras/1?tirarDaAgenda=true"));
    }

    @Test
    void comprasDePassagemSoParaAdmin() throws Exception {
        for (var pedido : pedidosDeCompras())
            mvc.perform(pedido.header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());
        for (var pedido : pedidosDeCompras())
            mvc.perform(pedido.header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        for (var pedido : pedidosDeCompras())
            mvc.perform(pedido.header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        for (var pedido : pedidosDeCompras())
            mvc.perform(pedido).andExpect(status().isUnauthorized());
        org.mockito.Mockito.verify(comprasDePassagemService, org.mockito.Mockito.times(1)).desfazer(1L, true);
    }

    private static java.util.List<org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder> pedidosDeComprados() {
        String compra = "{\"valorPago\":10,\"compradoEm\":\"2026-12-20\"}";
        String nova = "{\"produtoId\":7,\"compra\":" + compra + "}";
        return java.util.List.of(get("/v1/precos/compras"),
                post("/v1/precos/compras").contentType(MediaType.APPLICATION_JSON).content(nova),
                put("/v1/precos/compras/1").contentType(MediaType.APPLICATION_JSON).content(compra),
                delete("/v1/precos/compras/1"));
    }

    @Test
    void comprasDeProdutoSoParaAdmin() throws Exception {
        for (var pedido : pedidosDeComprados())
            mvc.perform(pedido.header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());
        for (var pedido : pedidosDeComprados())
            mvc.perform(pedido.header("Authorization", bearer(1L))).andExpect(status().isForbidden());
        for (var pedido : pedidosDeComprados())
            mvc.perform(pedido.header("X-API-KEY", "chave-integracao")).andExpect(status().isForbidden());
        for (var pedido : pedidosDeComprados())
            mvc.perform(pedido).andExpect(status().isUnauthorized());
        org.mockito.Mockito.verify(comprasDeProdutoService, org.mockito.Mockito.times(1)).desfazer(1L);
    }

    @Test
    void passagensSoParaAdmin() throws Exception {
        String rota = "{\"nome\":\"Teste\"}";
        mvc.perform(get("/v1/passagens").header("Authorization", bearer(3L))).andExpect(status().is2xxSuccessful());
        mvc.perform(post("/v1/passagens/rotas").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(rota)).andExpect(status().is2xxSuccessful());
        mvc.perform(put("/v1/passagens/rotas/1").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content(rota)).andExpect(status().is2xxSuccessful());
        mvc.perform(put("/v1/passagens/rotas/1/ativa").header("Authorization", bearer(3L))
                .contentType(MediaType.APPLICATION_JSON).content("{\"ativa\":false}")).andExpect(status().is2xxSuccessful());
        mvc.perform(delete("/v1/passagens/rotas/1?historico=true").header("Authorization", bearer(3L)))
                .andExpect(status().is2xxSuccessful());

        for (var cabecalho : java.util.List.of(new String[]{"Authorization", bearer(1L)},
                new String[]{"X-API-KEY", "chave-integracao"})) {
            mvc.perform(get("/v1/passagens").header(cabecalho[0], cabecalho[1])).andExpect(status().isForbidden());
            mvc.perform(post("/v1/passagens/rotas").header(cabecalho[0], cabecalho[1])
                    .contentType(MediaType.APPLICATION_JSON).content(rota)).andExpect(status().isForbidden());
            mvc.perform(put("/v1/passagens/rotas/1").header(cabecalho[0], cabecalho[1])
                    .contentType(MediaType.APPLICATION_JSON).content(rota)).andExpect(status().isForbidden());
            mvc.perform(put("/v1/passagens/rotas/1/ativa").header(cabecalho[0], cabecalho[1])
                    .contentType(MediaType.APPLICATION_JSON).content("{\"ativa\":false}")).andExpect(status().isForbidden());
            mvc.perform(delete("/v1/passagens/rotas/1?historico=true").header(cabecalho[0], cabecalho[1]))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get("/v1/passagens")).andExpect(status().isUnauthorized());
        mvc.perform(put("/v1/passagens/rotas/1/ativa").contentType(MediaType.APPLICATION_JSON).content("{\"ativa\":false}"))
                .andExpect(status().isUnauthorized());
        org.mockito.Mockito.verify(rotasPassagemService).remover(1L, true);
        org.mockito.Mockito.verify(rotasPassagemService, org.mockito.Mockito.times(1)).remover(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyBoolean());
    }
}

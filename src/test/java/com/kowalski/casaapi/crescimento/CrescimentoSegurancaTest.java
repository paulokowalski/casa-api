package com.kowalski.casaapi.crescimento;

import com.kowalski.casaapi.comum.ApiExceptionHandler;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.config.ApiKeyAuthFilter;
import com.kowalski.casaapi.config.SecurityConfig;
import com.kowalski.casaapi.config.security.ErroSegurancaJson;
import com.kowalski.casaapi.config.security.JwtConfig;
import com.kowalski.casaapi.config.security.PessoaJwtConverter;
import com.kowalski.casaapi.crescimento.api.CrescimentoExceptionHandler;
import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.crescimento.comum.CrescimentoConfig;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.crianca.CriancaController;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.foto.CookieDasFotos;
import com.kowalski.casaapi.crescimento.foto.FotoController;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import com.kowalski.casaapi.crescimento.foto.Variante;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {CriancaController.class, FotoController.class})
@Import({RelogioConfig.class, SecurityConfig.class, JwtConfig.class, PessoaJwtConverter.class, ApiKeyAuthFilter.class, UsuarioLogado.class,
        ApiExceptionHandler.class, CrescimentoExceptionHandler.class, ErroSegurancaJson.class, CrescimentoConfig.class})
@TestPropertySource(properties = {"auth.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres", "api.key=chave-integracao"})
class CrescimentoSegurancaTest {

    @Autowired MockMvc mvc;
    @Autowired JwtEncoder jwtEncoder;
    @MockitoBean CriancaService criancaService;
    @MockitoBean FotoService fotoService;
    @MockitoBean PessoaService pessoaService;

    @Test
    void dadosDasCriancasExigemLogin() throws Exception {
        mvc.perform(get("/v1/crescimento/criancas/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/crescimento/familias/" + UUID.randomUUID() + "/criancas")).andExpect(status().isUnauthorized());
    }

    @Test
    void arquivoDaFotoSemLoginDa401() throws Exception {
        mvc.perform(get(arquivo(UUID.randomUUID()))).andExpect(status().isUnauthorized());
        verifyNoInteractions(fotoService);
    }

    @Test
    void arquivoDaFotoAbreComOCookieDasFotosEFicaEmCacheUmAno() throws Exception {
        UUID id = UUID.randomUUID();
        when(fotoService.arquivo(id, Variante.MINI)).thenReturn(new ByteArrayResource(new byte[]{1, 2}));
        mvc.perform(get(arquivo(id)).cookie(new Cookie(CookieDasFotos.NOME, token(1L))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, private, immutable"));
    }

    @Test
    void arquivoDaFotoAbreComOLoginNoCabecalho() throws Exception {
        UUID id = UUID.randomUUID();
        when(fotoService.arquivo(id, Variante.MEDIA)).thenReturn(new ByteArrayResource(new byte[]{1}));
        mvc.perform(get("/v1/crescimento/fotos/" + id + "/arquivo").param("v", "MEDIA").header("Authorization", "Bearer " + token(1L)))
                .andExpect(status().isOk());
    }

    @Test
    void cookieDasFotosComTokenInvalidoDa401() throws Exception {
        mvc.perform(get(arquivo(UUID.randomUUID())).cookie(new Cookie(CookieDasFotos.NOME, "abc.def.ghi")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(fotoService);
    }

    @Test
    void cabecalhoInvalidoNaoCaiNoCookie() throws Exception {
        mvc.perform(get(arquivo(UUID.randomUUID())).header("Authorization", "Bearer abc.def.ghi")
                        .cookie(new Cookie(CookieDasFotos.NOME, token(1L))))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(fotoService);
    }

    @Test
    void cookieDasFotosNaoValeEmOutraRota() throws Exception {
        mvc.perform(get("/v1/crescimento/criancas/" + UUID.randomUUID()).cookie(new Cookie(CookieDasFotos.NOME, token(1L))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/crescimento/fotos/" + UUID.randomUUID()).cookie(new Cookie(CookieDasFotos.NOME, token(1L))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fotoDeFamiliaDeOutroDa404SemCorpo() throws Exception {
        UUID id = UUID.randomUUID();
        when(fotoService.arquivo(id, Variante.MINI)).thenThrow(new NaoEncontradoException("Foto não encontrada"));
        mvc.perform(get(arquivo(id)).cookie(new Cookie(CookieDasFotos.NOME, token(1L))))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void abrirAsFotosGravaOCookieSoParaAsFotos() throws Exception {
        String token = token(1L);
        String cookie = mvc.perform(post("/v1/crescimento/fotos/sessao").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getHeader("Set-Cookie");
        assertThat(cookie).startsWith(CookieDasFotos.NOME + "=" + token + ";")
                .contains("Path=/v1/crescimento/fotos", "HttpOnly", "SameSite=Strict")
                .doesNotContain("Secure")
                .containsPattern("Max-Age=(59\\d|600);");
    }

    @Test
    void emHttpsOCookieDasFotosESeguro() throws Exception {
        mvc.perform(post("/v1/crescimento/fotos/sessao").secure(true).header("Authorization", "Bearer " + token(1L)))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("; Secure")));
    }

    @Test
    void cookieDasFotosLevaOCaminhoDaAplicacao() throws Exception {
        mvc.perform(post("/casa-api/v1/crescimento/fotos/sessao").contextPath("/casa-api").header("Authorization", "Bearer " + token(1L)))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Path=/casa-api/v1/crescimento/fotos;")));
    }

    @Test
    void abrirAsFotosExigeLogin() throws Exception {
        mvc.perform(post("/v1/crescimento/fotos/sessao")).andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/crescimento/fotos/sessao").cookie(new Cookie(CookieDasFotos.NOME, token(1L))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fecharAsFotosApagaOCookieEOCacheMesmoSemLogin() throws Exception {
        mvc.perform(delete("/v1/crescimento/fotos/sessao"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.startsWith(CookieDasFotos.NOME + "=;"),
                        org.hamcrest.Matchers.containsString("Path=/v1/crescimento/fotos"),
                        org.hamcrest.Matchers.containsString("Max-Age=0"))))
                .andExpect(header().string("Clear-Site-Data", "\"cache\""));
    }

    private static String arquivo(UUID id) {
        return "/v1/crescimento/fotos/" + id + "/arquivo?v=MINI";
    }

    private String token(long pessoaId) {
        when(pessoaService.porId(pessoaId)).thenReturn(Optional.of(pessoa(pessoaId)));
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(pessoaId)).issuedAt(agora).expiresAt(agora.plusSeconds(600)).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static Pessoa pessoa(long id) {
        Pessoa p = new Pessoa();
        com(p, "id", id);
        com(p, "nome", "Ana");
        com(p, "email", "ana@exemplo.com");
        p.definirPapel(Papel.USUARIO);
        p.ativar();
        com(p, "senhaHash", "hash");
        return p;
    }
}

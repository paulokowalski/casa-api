package com.kowalski.casaapi.config.security;

import com.kowalski.casaapi.crescimento.foto.CookieDasFotos;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class TokenDoCookieDasFotosTest {

    private static final String FOTOS = "/v1/crescimento/fotos/";
    private static final String ARQUIVO = FOTOS + "0b9e7c1e-6a43-4c39-9d36-2f1b6f4f6b11/arquivo";
    private static final String CONTEXTO = "/casa-api";

    private final TokenDoCookieDasFotos resolvedor = new TokenDoCookieDasFotos();

    @Test
    void naFotoLeOTokenDoCookie() {
        assertThat(resolvedor.resolve(requisicao("GET", "", ARQUIVO, cookie("tok")))).isEqualTo("tok");
    }

    @Test
    void reconheceAFotoComOCaminhoDaAplicacao() {
        assertThat(resolvedor.resolve(requisicao("GET", CONTEXTO, CONTEXTO + ARQUIVO, cookie("tok")))).isEqualTo("tok");
    }

    @Test
    void oCabecalhoVenceOCookie() {
        var r = requisicao("GET", "", ARQUIVO, cookie("do-cookie"));
        r.addHeader("Authorization", "Bearer do-cabecalho");
        assertThat(resolvedor.resolve(r)).isEqualTo("do-cabecalho");
    }

    @Test
    void cookieVazioNaoConta() {
        assertThat(resolvedor.resolve(requisicao("GET", "", ARQUIVO, cookie("")))).isNull();
    }

    @Test
    void outrosCookiesNaoContam() {
        assertThat(resolvedor.resolve(requisicao("GET", "", ARQUIVO, new Cookie("outro", "tok")))).isNull();
        assertThat(resolvedor.resolve(requisicao("GET", "", ARQUIVO))).isNull();
    }

    @Test
    void soNoGetDoArquivo() {
        for (String metodo : new String[]{"POST", "PUT", "DELETE"})
            assertThat(resolvedor.resolve(requisicao(metodo, "", ARQUIVO, cookie("tok")))).as(metodo).isNull();
    }

    @Test
    void cookieNaoValeForaDoArquivoDaFoto() {
        for (String caminho : new String[]{FOTOS + "sessao", FOTOS + "x", FOTOS + "x/arquivo/y", "/v1/crescimento/criancas/x",
                CONTEXTO + ARQUIVO})
            assertThat(resolvedor.resolve(requisicao("GET", "", caminho, cookie("tok")))).as(caminho).isNull();
    }

    private static Cookie cookie(String valor) {
        return new Cookie(CookieDasFotos.NOME, valor);
    }

    private static MockHttpServletRequest requisicao(String metodo, String contexto, String uri, Cookie... cookies) {
        var r = new MockHttpServletRequest(metodo, uri);
        r.setContextPath(contexto);
        if (cookies.length > 0) r.setCookies(cookies);
        return r;
    }
}

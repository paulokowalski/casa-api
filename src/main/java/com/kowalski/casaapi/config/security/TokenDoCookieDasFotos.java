package com.kowalski.casaapi.config.security;

import com.kowalski.casaapi.crescimento.foto.CookieDasFotos;
import com.kowalski.casaapi.crescimento.foto.FotoController;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Arrays;

public class TokenDoCookieDasFotos implements BearerTokenResolver {

    private static final PathPattern ARQUIVO_DA_FOTO = PathPatternParser.defaultInstance.parse(FotoController.CAMINHO_ARQUIVO);

    private final DefaultBearerTokenResolver cabecalho = new DefaultBearerTokenResolver();

    @Override
    public String resolve(HttpServletRequest requisicao) {
        String token = cabecalho.resolve(requisicao);
        if (token != null || !arquivoDaFoto(requisicao) || requisicao.getCookies() == null) return token;
        return Arrays.stream(requisicao.getCookies())
                .filter(c -> CookieDasFotos.NOME.equals(c.getName()) && !c.getValue().isBlank())
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    private static boolean arquivoDaFoto(HttpServletRequest requisicao) {
        String caminho = requisicao.getRequestURI().substring(requisicao.getContextPath().length());
        return HttpMethod.GET.matches(requisicao.getMethod()) && ARQUIVO_DA_FOTO.matches(PathContainer.parsePath(caminho));
    }
}

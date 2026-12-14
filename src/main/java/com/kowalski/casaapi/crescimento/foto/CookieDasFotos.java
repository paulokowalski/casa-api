package com.kowalski.casaapi.crescimento.foto;

import org.springframework.http.ResponseCookie;

import java.time.Duration;

public final class CookieDasFotos {

    public static final String NOME = "casa_fotos";
    static final String CAMINHO = "/v1/crescimento/fotos";

    private CookieDasFotos() {
    }

    static ResponseCookie abrir(String token, Duration validade, String contexto, boolean https) {
        return base(token, contexto, https).maxAge(validade.isNegative() ? Duration.ZERO : validade).build();
    }

    static ResponseCookie fechar(String contexto, boolean https) {
        return base("", contexto, https).maxAge(Duration.ZERO).build();
    }

    private static ResponseCookie.ResponseCookieBuilder base(String valor, String contexto, boolean https) {
        return ResponseCookie.from(NOME, valor)
                .path(contexto + CAMINHO)
                .httpOnly(true)
                .secure(https)
                .sameSite("Strict");
    }
}

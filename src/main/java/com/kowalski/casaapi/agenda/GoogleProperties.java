package com.kowalski.casaapi.agenda;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "google")
public record GoogleProperties(String clientId, String clientSecret, String chaveTokens, String redirectUri) {

    public static final String REDIRECT_PADRAO = "http://127.0.0.1";

    public boolean configurado() {
        return preenchido(clientId) && preenchido(clientSecret) && preenchido(chaveTokens);
    }

    public String redirect() {
        return preenchido(redirectUri) ? redirectUri : REDIRECT_PADRAO;
    }

    private static boolean preenchido(String s) {
        return s != null && !s.isBlank();
    }
}

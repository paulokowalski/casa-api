package com.kowalski.casaapi.config.homeassistant;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "home-assistant")
/** datasource: histórico (somente leitura); url e token: API REST do HA, para mandar comandos aos ares. */
public record HomeAssistantProperties(Datasource datasource, String url, String token) {

    public HomeAssistantProperties {
        datasource = datasource == null ? new Datasource(null, null, null) : datasource;
    }

    public boolean temApi() {
        return !vazio(url) && !vazio(token);
    }

    public boolean configurado() {
        return !vazio(datasource.url());
    }

    public record Datasource(String url, String username, String password) {
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }
}

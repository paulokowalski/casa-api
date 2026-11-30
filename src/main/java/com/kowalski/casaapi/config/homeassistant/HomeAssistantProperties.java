package com.kowalski.casaapi.config.homeassistant;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "home-assistant")
public record HomeAssistantProperties(Datasource datasource) {

    public HomeAssistantProperties {
        datasource = datasource == null ? new Datasource(null, null, null) : datasource;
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

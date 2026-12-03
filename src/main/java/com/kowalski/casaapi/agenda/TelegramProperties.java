package com.kowalski.casaapi.agenda;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "telegram")
public record TelegramProperties(String token) {

    public boolean configurado() {
        return token != null && !token.isBlank();
    }
}

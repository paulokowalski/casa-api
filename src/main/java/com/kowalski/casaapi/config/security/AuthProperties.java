package com.kowalski.casaapi.config.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "auth")
public record AuthProperties(Jwt jwt) {

    public record Jwt(String secret, Integer expiracaoHoras) {
    }
}

package com.kowalski.casaapi.veiculo;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fipe")
public record FipeProperties(String url, String token) {

    public FipeProperties {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Configure fipe.url (endereço da API da tabela FIPE)");
        }
        url = url.strip().replaceAll("/+$", "");
        token = token == null || token.isBlank() ? null : token.strip();
    }

    public boolean temToken() {
        return token != null;
    }
}

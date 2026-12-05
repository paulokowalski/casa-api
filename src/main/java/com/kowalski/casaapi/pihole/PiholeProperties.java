package com.kowalski.casaapi.pihole;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pihole")
public record PiholeProperties(String url, String senha) {

    public PiholeProperties {
        url = url == null || url.isBlank() ? null : url.strip().replaceAll("/+$", "");
        senha = senha == null || senha.isBlank() ? null : senha;
    }

    public boolean configurado() {
        return url != null && senha != null;
    }

    @Override
    public String toString() {
        return "PiholeProperties[url=" + url + ", senha=" + (senha == null ? "vazia" : "***") + "]";
    }
}

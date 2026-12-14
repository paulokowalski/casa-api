package com.kowalski.casaapi.crescimento.comum;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "crescimento")
public record CrescimentoProperties(String fotosDiretorio, Integer fotoMaxMegapixels) {

    public CrescimentoProperties {
        if (fotoMaxMegapixels == null || fotoMaxMegapixels < 1) fotoMaxMegapixels = 16;
    }
}

package com.kowalski.casaapi.crescimento.foto;

import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoUrls;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

final class EnderecosDaFoto {

    private EnderecosDaFoto() {
    }

    static FotoUrls de(UUID fotoId) {
        String base = caminhoApi() + "/v1/crescimento/fotos/" + fotoId + "/arquivo";
        return new FotoUrls(url(base, Variante.MINI), url(base, Variante.MEDIA), url(base, Variante.ORIGINAL));
    }

    private static String url(String base, Variante v) {
        return base + "?v=" + v.name();
    }

    private static String caminhoApi() {
        try {
            String p = ServletUriComponentsBuilder.fromCurrentContextPath().build().getPath();
            return p == null ? "" : p;
        } catch (IllegalStateException _) {
            return "";
        }
    }
}

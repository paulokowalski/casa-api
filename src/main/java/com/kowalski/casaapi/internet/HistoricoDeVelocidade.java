package com.kowalski.casaapi.internet;

import java.util.List;
import java.util.Map;

import static com.kowalski.casaapi.servidor.LeitorHost.decimal;
import static com.kowalski.casaapi.servidor.LeitorHost.em;
import static com.kowalski.casaapi.servidor.LeitorHost.inteiro;
import static com.kowalski.casaapi.servidor.LeitorHost.lista;
import static com.kowalski.casaapi.servidor.LeitorHost.local;
import static com.kowalski.casaapi.servidor.LeitorHost.logico;
import static com.kowalski.casaapi.servidor.LeitorHost.texto;

final class HistoricoDeVelocidade {

    private HistoricoDeVelocidade() {
    }

    static List<InternetResponse.TesteVelocidade> testes(Map<String, Object> v) {
        return lista(v.get("historico")).stream()
                .filter(t -> local(em(t, "testadoEm")) != null)
                .map(t -> new InternetResponse.TesteVelocidade(local(em(t, "testadoEm")),
                        Boolean.TRUE.equals(logico(em(t, "ok"))),
                        decimal(em(t, "downloadMbps")), decimal(em(t, "uploadMbps")), decimal(em(t, "latenciaMs")),
                        decimal(em(t, "jitterMs")), decimal(em(t, "latenciaCargaMs")), inteiro(em(t, "bytes")),
                        texto(em(t, "erro"))))
                .toList();
    }
}

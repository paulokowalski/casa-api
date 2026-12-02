package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.MonitorProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Nome de cada container pelo ID, lido do Docker (pelo docker-proxy), para a lista de processos. */
@Component
public class LeitorContainers {

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LISTA = new ParameterizedTypeReference<>() { };

    private final RestClient http;

    public LeitorContainers(MonitorProperties props) {
        if (!props.containersHabilitados()) {
            this.http = null;
            return;
        }
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(2));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().baseUrl(props.dockerUrl()).requestFactory(fabrica).build();
    }

    public boolean habilitado() {
        return http != null;
    }

    /** ID completo do container → nome (sem a barra inicial). Vazio quando desligado. */
    public Map<String, String> nomesPorId() {
        if (http == null) return Map.of();
        return nomesPorId(http.get().uri("/containers/json").retrieve().body(LISTA));
    }

    static Map<String, String> nomesPorId(List<Map<String, Object>> lista) {
        Map<String, String> nomes = new HashMap<>();
        for (Map<String, Object> c : lista == null ? List.<Map<String, Object>>of() : lista) {
            if (c.get("Id") instanceof String id) nomes.put(id, nome(c.get("Names")));
        }
        return nomes;
    }

    private static String nome(Object nomes) {
        if (nomes instanceof List<?> l && !l.isEmpty() && l.getFirst() != null) {
            return l.getFirst().toString().replaceFirst("^/", "");
        }
        return "?";
    }
}

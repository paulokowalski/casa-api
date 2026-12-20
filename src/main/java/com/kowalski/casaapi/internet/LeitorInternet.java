package com.kowalski.casaapi.internet;

import com.kowalski.casaapi.config.monitor.MonitorProperties;
import com.kowalski.casaapi.servidor.LeitorHost;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class LeitorInternet {
    static final Duration VALIDADE = Duration.ofMinutes(3);

    private final Path internet;
    private final Path velocidade;
    private final Clock relogio;

    public LeitorInternet(MonitorProperties props, Clock relogio) {
        Path host = props.hostArquivo() == null ? null : Path.of(props.hostArquivo());
        this.internet = host == null ? null : host.resolveSibling("internet.json");
        this.velocidade = host == null ? null : host.resolveSibling("velocidade.json");
        this.relogio = relogio;
    }

    public boolean habilitado() {
        return internet != null;
    }

    public Optional<Map<String, Object>> internet() {
        return ler(internet);
    }

    public Optional<Map<String, Object>> velocidade() {
        return ler(velocidade);
    }

    public Optional<Map<String, Object>> lerParaTela() {
        return internet().map(i -> {
            Map<String, Object> r = new LinkedHashMap<>(i);
            r.put("desatualizado", desatualizado(i, relogio.instant()));
            r.put("velocidade", velocidade().map(v -> v.get("ultimo")).orElse(null));
            return r;
        });
    }

    static boolean desatualizado(Map<String, Object> json, Instant agora) {
        OffsetDateTime lido = LeitorHost.data(json.get("lidoEm"));
        return lido == null || lido.toInstant().isBefore(agora.minus(VALIDADE));
    }

    private static Optional<Map<String, Object>> ler(Path arquivo) {
        if (arquivo == null || !Files.isReadable(arquivo)) return Optional.empty();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> json = JsonMapper.shared().readValue(arquivo, Map.class);
            return Optional.ofNullable(json);
        } catch (JacksonException _) {
            return Optional.empty();
        }
    }
}

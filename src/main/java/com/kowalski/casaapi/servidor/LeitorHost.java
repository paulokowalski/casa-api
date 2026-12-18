package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.MonitorProperties;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class LeitorHost {
    static final Duration VALIDADE = Duration.ofMinutes(5);

    private final Path arquivo;
    private final Clock relogio;

    public LeitorHost(MonitorProperties props, Clock relogio) {
        this.arquivo = props.hostArquivo() == null ? null : Path.of(props.hostArquivo());
        this.relogio = relogio;
    }

    public boolean habilitado() {
        return arquivo != null;
    }

    public Optional<Map<String, Object>> ler() {
        if (arquivo == null || !Files.isReadable(arquivo)) return Optional.empty();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> json = JsonMapper.shared().readValue(arquivo, Map.class);
            return Optional.ofNullable(json);
        } catch (JacksonException _) {
            return Optional.empty();
        }
    }

    public Optional<Map<String, Object>> lerParaTela() {
        return ler().map(json -> {
            Map<String, Object> r = new LinkedHashMap<>(json);
            r.put("desatualizado", desatualizado(json, relogio.instant()));
            return r;
        });
    }

    /**
     * ID completo → nome de cada container, da lista {@code docker.containers} que o timer casa-monitor-host grava
     * (o host roda o docker inspect; a API não fala com o Docker).
     */
    public static Map<String, String> nomesDosContainers(Map<String, Object> json) {
        Map<String, String> nomes = new LinkedHashMap<>();
        for (Object c : lista(em(json, "docker", "containers"))) {
            String id = texto(em(c, "id"));
            String nome = texto(em(c, "nome"));
            if (id != null && !id.isBlank() && nome != null) nomes.put(id, nome);
        }
        return nomes;
    }

    public static boolean desatualizado(Map<String, Object> json, Instant agora) {
        OffsetDateTime lido = data(json.get("lidoEm"));
        return lido == null || lido.toInstant().isBefore(agora.minus(VALIDADE));
    }

    public static Object em(Object raiz, String... caminho) {
        Object atual = raiz;
        for (String c : caminho) {
            if (!(atual instanceof Map<?, ?> m)) return null;
            atual = m.get(c);
        }
        return atual;
    }

    public static Double decimal(Object o) {
        return o instanceof Number n ? n.doubleValue() : null;
    }

    public static Long inteiro(Object o) {
        return o instanceof Number n ? n.longValue() : null;
    }

    public static Boolean logico(Object o) {
        return o instanceof Boolean b ? b : null;
    }

    public static String texto(Object o) {
        return o == null ? null : o.toString();
    }

    public static List<?> lista(Object o) {
        return o instanceof List<?> l ? l : List.of();
    }

    public static OffsetDateTime data(Object o) {
        if (o == null) return null;
        try {
            return OffsetDateTime.parse(o.toString());
        } catch (DateTimeParseException _) {
            return null;
        }
    }

    public static LocalDateTime local(Object o) {
        OffsetDateTime d = data(o);
        return d == null ? null : d.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}

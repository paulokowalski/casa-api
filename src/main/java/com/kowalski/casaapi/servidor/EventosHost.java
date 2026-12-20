package com.kowalski.casaapi.servidor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.kowalski.casaapi.servidor.LeitorHost.em;
import static com.kowalski.casaapi.servidor.LeitorHost.inteiro;
import static com.kowalski.casaapi.servidor.LeitorHost.lista;
import static com.kowalski.casaapi.servidor.LeitorHost.logico;
import static com.kowalski.casaapi.servidor.LeitorHost.texto;

public final class EventosHost {

    public static final String INFO = "info";
    public static final String SUCESSO = "sucesso";
    public static final String ATENCAO = "atencao";
    public static final String ERRO = "erro";

    static final int LEITURAS_PARA_QUEDA = 2;

    public record Evento(LocalDateTime quando, String tipo, String chave, String nivel, String mensagem) {
    }

    public static final class Estado {
        private Set<String> alertas;
        private Map<String, Boolean> servicos;
        private Map<String, Boolean> montagens;
        private Map<String, Long> reinicios;
        private Boolean tailscale;
        private Boolean reboot;
        private int leiturasSemInternet;
        private LocalDateTime internetCaiuEm;
        Map<String, AcessosVpn.Acesso> vpn = new HashMap<>();
        boolean inicializado;
    }

    private EventosHost() {
    }

    public static List<Evento> calcular(LocalDateTime agora, Map<String, Object> h, Estado estado) {
        List<Evento> eventos = new ArrayList<>();
        EventosComDataPropria.adicionar(h, eventos);
        mudancas(agora, h, estado, eventos);
        return eventos;
    }

    public static Evento boot(long bootEpoch) {
        LocalDateTime quando = LocalDateTime.ofInstant(Instant.ofEpochSecond(bootEpoch), ZoneId.systemDefault());
        return new Evento(quando, "boot", "boot|" + bootEpoch, ATENCAO, "Servidor ligado (reinício)");
    }

    private record Leitura(Set<String> alertas, Map<String, Boolean> servicos, Map<String, Boolean> montagens,
                           Map<String, Long> reinicios, Map<String, Boolean> oom, Boolean internet, Boolean tailscale,
                           Boolean reboot) {

        static Leitura de(Map<String, Object> h) {
            Set<String> alertas = new LinkedHashSet<>();
            lista(em(h, "alertas", "alertados")).forEach(a -> alertas.add(texto(a)));
            Map<String, Long> reinicios = new LinkedHashMap<>();
            Map<String, Boolean> oom = new LinkedHashMap<>();
            for (Object c : lista(em(h, "docker", "containers"))) {
                Long r = inteiro(em(c, "reinicios"));
                if (r != null) reinicios.put(texto(em(c, "nome")), r);
                oom.put(texto(em(c, "nome")), Boolean.TRUE.equals(logico(em(c, "oomKilled"))));
            }
            return new Leitura(alertas, servicos(h), montagens(h), reinicios, oom,
                    logico(em(h, "rede", "internet", "online")), logico(em(h, "rede", "tailscale", "online")),
                    logico(em(h, "atualizacoes", "reinicioNecessario")));
        }

        private static Map<String, Boolean> servicos(Map<String, Object> h) {
            Map<String, Boolean> servicos = new LinkedHashMap<>();
            for (Object s : lista(h.get("servicos"))) {
                if (!Boolean.TRUE.equals(logico(em(s, "instalado")))) continue;
                servicos.put(texto(em(s, "unidade")), Boolean.TRUE.equals(logico(em(s, "ok"))));
            }
            lista(h.get("unidadesFalhas")).forEach(u -> servicos.put(texto(u), false));
            return servicos;
        }

        private static Map<String, Boolean> montagens(Map<String, Object> h) {
            Map<String, Boolean> montagens = new LinkedHashMap<>();
            for (Object m : lista(em(h, "montagens", "discos"))) {
                montagens.put(texto(em(m, "ponto")), Boolean.TRUE.equals(logico(em(m, "montado")))
                        && !Boolean.TRUE.equals(logico(em(m, "somenteLeitura"))));
            }
            return montagens;
        }
    }

    private static void mudancas(LocalDateTime agora, Map<String, Object> h, Estado e, List<Evento> eventos) {
        Leitura atual = Leitura.de(h);
        NovosEventos novos = new NovosEventos(agora, eventos);
        if (e.inicializado) compararComAnterior(atual, e, novos);
        AcessosVpn.registrar(h, e, novos);
        internet(atual.internet(), e, novos);
        guardar(atual, e);
    }

    private static void compararComAnterior(Leitura atual, Estado e, NovosEventos novos) {
        for (String a : atual.alertas()) {
            if (!e.alertas.contains(a)) novos.estado("alerta", a, ERRO, "Alerta: " + a);
        }
        for (String a : e.alertas) {
            if (!atual.alertas().contains(a)) novos.estado("alerta", a, SUCESSO, "Resolvido: " + a);
        }
        atual.servicos().forEach((u, ok) -> novos.mudou("servico", u, e.servicos.get(u), ok,
                "Serviço com falha: " + u, "Serviço normalizado: " + u));
        atual.montagens().forEach((m, ok) -> novos.mudou("disco", m, e.montagens.get(m), ok,
                "Disco desmontado ou só leitura: " + m, "Disco montado de novo: " + m));
        atual.reinicios().forEach((c, r) -> {
            Long antes = e.reinicios.get(c);
            if (antes == null || r <= antes) return;
            String porque = Boolean.TRUE.equals(atual.oom().get(c)) ? " (sem memória: OOM)" : "";
            novos.estado("container", c, ATENCAO,
                    "Container %s reiniciou sozinho%s — %d reinício(s) no total".formatted(c, porque, r));
        });
        if (Boolean.TRUE.equals(e.tailscale) && Boolean.FALSE.equals(atual.tailscale())) {
            novos.estado("tailscale", "", ATENCAO, "Tailscale offline (acesso remoto fora)");
        }
        if (Boolean.FALSE.equals(e.tailscale) && Boolean.TRUE.equals(atual.tailscale())) {
            novos.estado("tailscale", "", SUCESSO, "Tailscale online de novo");
        }
        if (!Boolean.TRUE.equals(e.reboot) && Boolean.TRUE.equals(atual.reboot())) {
            novos.estado("reboot", "", ATENCAO, "Atualizações pedem reinício do servidor");
        }
    }

    private static void internet(Boolean online, Estado e, NovosEventos novos) {
        if (Boolean.FALSE.equals(online)) {
            e.leiturasSemInternet++;
            if (e.leiturasSemInternet != LEITURAS_PARA_QUEDA) return;
            e.internetCaiuEm = novos.agora.minusMinutes(LEITURAS_PARA_QUEDA - 1L);
            novos.eventos.add(estado(e.internetCaiuEm, e.internetCaiuEm.truncatedTo(ChronoUnit.MINUTES).toString(),
                    "internet", "", ERRO, "Internet fora do ar"));
        } else if (Boolean.TRUE.equals(online)) {
            if (e.internetCaiuEm != null) {
                long min = Math.max(Duration.between(e.internetCaiuEm, novos.agora).toMinutes(), 1);
                novos.estado("internet", "", SUCESSO, "Internet voltou (fora por ~%d min)".formatted(min));
            }
            e.leiturasSemInternet = 0;
            e.internetCaiuEm = null;
        }
    }

    private static void guardar(Leitura atual, Estado e) {
        e.alertas = atual.alertas();
        e.servicos = atual.servicos();
        e.montagens = atual.montagens();
        e.reinicios = atual.reinicios();
        e.tailscale = atual.tailscale();
        e.reboot = atual.reboot();
        e.inicializado = true;
    }

    static String tamanho(long bytes) {
        String[] unidades = {"B", "KB", "MB", "GB", "TB"};
        double v = bytes;
        int i = 0;
        while (v >= 1024 && i < unidades.length - 1) {
            v /= 1024;
            i++;
        }
        return i == 0 ? bytes + " B" : String.format(Locale.forLanguageTag("pt-BR"), "%.1f %s", v, unidades[i]);
    }

    static Evento estado(LocalDateTime quando, String minuto, String tipo, String sujeito, String nivel, String msg) {
        return new Evento(quando, tipo, tipo + "|" + nivel + "|" + minuto + "|" + hash(Objects.toString(sujeito, "")), nivel, msg);
    }

    static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 12);
        } catch (NoSuchAlgorithmException _) {
            return Integer.toHexString(s.hashCode());
        }
    }
}

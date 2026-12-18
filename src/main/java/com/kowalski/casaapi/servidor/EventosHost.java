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
import static com.kowalski.casaapi.servidor.LeitorHost.local;
import static com.kowalski.casaapi.servidor.LeitorHost.logico;
import static com.kowalski.casaapi.servidor.LeitorHost.texto;

public final class EventosHost {

    public static final String INFO = "info";
    public static final String SUCESSO = "sucesso";
    public static final String ATENCAO = "atencao";
    public static final String ERRO = "erro";

    static final int LEITURAS_PARA_QUEDA = 2;

    static final Duration VPN_OCIOSO = Duration.ofMinutes(5);
    static final Duration VPN_HANDSHAKE_RECENTE = Duration.ofMinutes(3);
    static final Duration VPN_APARELHO_NOVO = Duration.ofDays(7);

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
        private Map<String, AcessoVpn> vpn = new HashMap<>();
        private boolean inicializado;
    }

    private static final class AcessoVpn {
        private long recebidos;
        private long enviados;
        private String handshake;
        private boolean acessando;
        private LocalDateTime inicio;
        private LocalDateTime ultimoTrafego;
        private long bytes;

        private static AcessoVpn lido(Object aparelho) {
            AcessoVpn a = new AcessoVpn();
            a.recebidos = naoNulo(inteiro(em(aparelho, "recebidos")));
            a.enviados = naoNulo(inteiro(em(aparelho, "enviados")));
            a.handshake = texto(em(aparelho, "ultimoHandshake"));
            return a;
        }

        private void primeiraLeitura(LocalDateTime agora) {
            LocalDateTime hs = local(handshake);
            if (hs != null && !hs.isBefore(agora.minus(VPN_HANDSHAKE_RECENTE))) {
                acessando = true;
                ultimoTrafego = agora;
            }
        }

        private void continuar(AcessoVpn antes, String id, String desc, NovosEventos novos) {
            acessando = antes.acessando;
            inicio = antes.inicio;
            ultimoTrafego = antes.ultimoTrafego;
            bytes = antes.bytes;
            long delta = (recebidos >= antes.recebidos ? recebidos - antes.recebidos : recebidos)
                    + (enviados >= antes.enviados ? enviados - antes.enviados : enviados);
            boolean trafego = delta > 0 || (handshake != null && !handshake.equals(antes.handshake));
            if (trafego) comTrafego(delta, id, desc, novos);
            else if (acessando && ultimoTrafego != null && !ultimoTrafego.isAfter(novos.agora.minus(VPN_OCIOSO)))
                parouDeAcessar(id, desc, novos);
        }

        private void comTrafego(long delta, String id, String desc, NovosEventos novos) {
            if (!acessando) {
                acessando = true;
                inicio = novos.agora;
                bytes = 0;
                novos.estado("tailscale", "inicio|" + id, INFO, desc + " começou a acessar o servidor pela VPN");
            }
            bytes += delta;
            ultimoTrafego = novos.agora;
        }

        private void parouDeAcessar(String id, String desc, NovosEventos novos) {
            String detalhe = inicio == null
                    ? "%s trocados desde que a API subiu".formatted(tamanho(bytes))
                    : "%d min, %s trocados".formatted(
                            Math.max(Duration.between(inicio, ultimoTrafego).toMinutes(), 1), tamanho(bytes));
            novos.estado("tailscale", "fim|" + id, INFO,
                    "%s parou de acessar o servidor pela VPN (%s)".formatted(desc, detalhe));
            acessando = false;
            inicio = null;
            bytes = 0;
        }
    }

    private EventosHost() {
    }

    public static List<Evento> calcular(LocalDateTime agora, Map<String, Object> h, Estado estado) {
        List<Evento> eventos = new ArrayList<>();
        comDataPropria(h, eventos);
        mudancas(agora, h, estado, eventos);
        return eventos;
    }

    public static Evento boot(long bootEpoch) {
        LocalDateTime quando = LocalDateTime.ofInstant(Instant.ofEpochSecond(bootEpoch), ZoneId.systemDefault());
        return new Evento(quando, "boot", "boot|" + bootEpoch, ATENCAO, "Servidor ligado (reinício)");
    }

    private static void comDataPropria(Map<String, Object> h, List<Evento> eventos) {
        loginsSsh(h, eventos);
        backup(h, eventos);
        kernel(h, eventos);
    }

    private static void loginsSsh(Map<String, Object> h, List<Evento> eventos) {
        for (Object l : lista(h.get("loginsSsh"))) {
            LocalDateTime quando = local(em(l, "quando"));
            if (quando == null) continue;
            String origem = texto(em(l, "origem"));
            eventos.add(new Evento(quando, "ssh", "ssh|" + texto(em(l, "quando")) + "|" + origem, INFO,
                    "Login SSH de %s vindo de %s (%s)".formatted(texto(em(l, "usuario")), origem, texto(em(l, "metodo")))));
        }
    }

    private static void backup(Map<String, Object> h, List<Evento> eventos) {
        Object exec = em(h, "backup", "ultimaExecucao");
        LocalDateTime inicio = local(em(exec, "inicio"));
        LocalDateTime fim = local(em(exec, "fim"));
        if (inicio == null || fim == null || fim.isBefore(inicio) || Boolean.TRUE.equals(logico(em(exec, "rodandoAgora")))) return;
        boolean ok = Boolean.TRUE.equals(logico(em(exec, "sucesso")));
        long minutos = Duration.between(inicio, fim).toMinutes();
        Long falhas = inteiro(em(exec, "falhas"));
        eventos.add(new Evento(fim, "backup", "backup|" + texto(em(exec, "inicio")), ok ? SUCESSO : ERRO,
                ok ? "Backup concluído em %d min".formatted(minutos)
                        : "Backup terminou com %s falha(s) — veja journalctl -u backup-servidor"
                        .formatted(falhas == null ? "?" : falhas)));
    }

    private static void kernel(Map<String, Object> h, List<Evento> eventos) {
        for (Object o : lista(em(h, "kernel", "ultimos"))) {
            String linha = texto(o);
            if (linha == null || linha.isBlank()) continue;
            int espaco = linha.indexOf(' ');
            LocalDateTime quando = espaco > 0 ? local(linha.substring(0, espaco)) : null;
            if (quando == null) continue;
            String msg = linha.substring(espaco + 1);
            int k = msg.indexOf("kernel: ");
            if (k >= 0) msg = msg.substring(k + 8);
            eventos.add(new Evento(quando, "kernel", "kernel|" + hash(linha), ERRO, "Kernel: " + msg));
        }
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

    private static final class NovosEventos {
        private final LocalDateTime agora;
        private final String minuto;
        private final List<Evento> eventos;

        private NovosEventos(LocalDateTime agora, List<Evento> eventos) {
            this.agora = agora;
            this.minuto = agora.truncatedTo(ChronoUnit.MINUTES).toString();
            this.eventos = eventos;
        }

        private void estado(String tipo, String sujeito, String nivel, String mensagem) {
            eventos.add(EventosHost.estado(agora, minuto, tipo, sujeito, nivel, mensagem));
        }

        private void mudou(String tipo, String sujeito, Boolean antes, boolean agoraOk, String falha, String voltou) {
            if (Boolean.TRUE.equals(antes) && !agoraOk) estado(tipo, sujeito, ERRO, falha);
            if (Boolean.FALSE.equals(antes) && agoraOk) estado(tipo, sujeito, SUCESSO, voltou);
        }
    }

    private static void mudancas(LocalDateTime agora, Map<String, Object> h, Estado e, List<Evento> eventos) {
        Leitura atual = Leitura.de(h);
        NovosEventos novos = new NovosEventos(agora, eventos);
        if (e.inicializado) compararComAnterior(atual, e, novos);
        acessosVpn(h, e, novos);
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

    private static void acessosVpn(Map<String, Object> h, Estado e, NovosEventos novos) {
        Object ts = em(h, "rede", "tailscale");
        if (!(em(ts, "aparelhos") instanceof List<?> aparelhos)) return;
        String eu = texto(em(ts, "usuario"));
        Map<String, AcessoVpn> atual = new HashMap<>();
        for (Object a : aparelhos) {
            String id = texto(em(a, "id"));
            if (id == null) continue;
            String desc = descricaoAparelho(a, eu);
            avisarAparelhoNovo(a, id, desc, novos);
            AcessoVpn agora = AcessoVpn.lido(a);
            AcessoVpn antes = e.vpn.get(id);
            if (antes == null && !e.inicializado) agora.primeiraLeitura(novos.agora);
            else agora.continuar(antes == null ? new AcessoVpn() : antes, id, desc, novos);
            atual.put(id, agora);
        }
        e.vpn = atual;
    }

    private static void avisarAparelhoNovo(Object a, String id, String desc, NovosEventos novos) {
        LocalDateTime criado = local(em(a, "criado"));
        if (criado != null && criado.isAfter(novos.agora.minus(VPN_APARELHO_NOVO))) {
            novos.eventos.add(new Evento(criado, "tailscale", "tailscale-novo|" + id, ATENCAO,
                    "Aparelho novo na rede Tailscale: " + desc));
        }
    }

    private static String descricaoAparelho(Object a, String eu) {
        String nome = Objects.toString(texto(em(a, "nome")), "aparelho sem nome");
        List<String> partes = new ArrayList<>();
        if (texto(em(a, "so")) != null && !texto(em(a, "so")).isBlank()) partes.add(texto(em(a, "so")));
        if (texto(em(a, "ip")) != null) partes.add(texto(em(a, "ip")));
        String dono = texto(em(a, "dono"));
        if (dono != null && !dono.equals(eu)) partes.add("de " + dono);
        return partes.isEmpty() ? nome : nome + " (" + String.join(" · ", partes) + ")";
    }

    private static long naoNulo(Long v) {
        return v == null ? 0 : v;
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

    private static Evento estado(LocalDateTime quando, String minuto, String tipo, String sujeito, String nivel, String msg) {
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

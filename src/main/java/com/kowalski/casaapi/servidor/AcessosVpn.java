package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.EventosHost.Evento;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.kowalski.casaapi.servidor.EventosHost.ATENCAO;
import static com.kowalski.casaapi.servidor.EventosHost.INFO;
import static com.kowalski.casaapi.servidor.EventosHost.tamanho;
import static com.kowalski.casaapi.servidor.LeitorHost.em;
import static com.kowalski.casaapi.servidor.LeitorHost.inteiro;
import static com.kowalski.casaapi.servidor.LeitorHost.local;
import static com.kowalski.casaapi.servidor.LeitorHost.texto;

final class AcessosVpn {

    static final Duration VPN_OCIOSO = Duration.ofMinutes(5);
    static final Duration VPN_HANDSHAKE_RECENTE = Duration.ofMinutes(3);
    static final Duration VPN_APARELHO_NOVO = Duration.ofDays(7);

    private AcessosVpn() {
    }

    static final class Acesso {
        private long recebidos;
        private long enviados;
        private String handshake;
        private boolean acessando;
        private LocalDateTime inicio;
        private LocalDateTime ultimoTrafego;
        private long bytes;

        private static Acesso lido(Object aparelho) {
            Acesso a = new Acesso();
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

        private void continuar(Acesso antes, String id, String desc, NovosEventos novos) {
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

    static void registrar(Map<String, Object> h, EventosHost.Estado e, NovosEventos novos) {
        Object ts = em(h, "rede", "tailscale");
        if (!(em(ts, "aparelhos") instanceof List<?> aparelhos)) return;
        String eu = texto(em(ts, "usuario"));
        Map<String, Acesso> atual = new HashMap<>();
        for (Object a : aparelhos) {
            String id = texto(em(a, "id"));
            if (id == null) continue;
            String desc = descricaoAparelho(a, eu);
            avisarAparelhoNovo(a, id, desc, novos);
            Acesso agora = Acesso.lido(a);
            Acesso antes = e.vpn.get(id);
            if (antes == null && !e.inicializado) agora.primeiraLeitura(novos.agora);
            else agora.continuar(antes == null ? new Acesso() : antes, id, desc, novos);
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
}

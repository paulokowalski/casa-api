package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.EventosHost.Evento;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.kowalski.casaapi.servidor.EventosHost.ERRO;
import static com.kowalski.casaapi.servidor.EventosHost.INFO;
import static com.kowalski.casaapi.servidor.EventosHost.SUCESSO;
import static com.kowalski.casaapi.servidor.LeitorHost.em;
import static com.kowalski.casaapi.servidor.LeitorHost.inteiro;
import static com.kowalski.casaapi.servidor.LeitorHost.lista;
import static com.kowalski.casaapi.servidor.LeitorHost.local;
import static com.kowalski.casaapi.servidor.LeitorHost.logico;
import static com.kowalski.casaapi.servidor.LeitorHost.texto;

final class EventosComDataPropria {

    private EventosComDataPropria() {
    }

    static void adicionar(Map<String, Object> h, List<Evento> eventos) {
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
            eventos.add(new Evento(quando, "kernel", "kernel|" + EventosHost.hash(linha), ERRO, "Kernel: " + msg));
        }
    }
}

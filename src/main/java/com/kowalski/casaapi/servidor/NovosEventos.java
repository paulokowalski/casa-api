package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.EventosHost.Evento;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static com.kowalski.casaapi.servidor.EventosHost.ERRO;
import static com.kowalski.casaapi.servidor.EventosHost.SUCESSO;

final class NovosEventos {
    final LocalDateTime agora;
    private final String minuto;
    final List<Evento> eventos;

    NovosEventos(LocalDateTime agora, List<Evento> eventos) {
        this.agora = agora;
        this.minuto = agora.truncatedTo(ChronoUnit.MINUTES).toString();
        this.eventos = eventos;
    }

    void estado(String tipo, String sujeito, String nivel, String mensagem) {
        eventos.add(EventosHost.estado(agora, minuto, tipo, sujeito, nivel, mensagem));
    }

    void mudou(String tipo, String sujeito, Boolean antes, boolean agoraOk, String falha, String voltou) {
        if (Boolean.TRUE.equals(antes) && !agoraOk) estado(tipo, sujeito, ERRO, falha);
        if (Boolean.FALSE.equals(antes) && agoraOk) estado(tipo, sujeito, SUCESSO, voltou);
    }
}

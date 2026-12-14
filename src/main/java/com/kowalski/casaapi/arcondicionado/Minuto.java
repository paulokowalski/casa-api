package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;

import java.time.LocalDateTime;

public record Minuto(LocalDateTime em, LocalDateTime recebidoEm, Leitura leitura, Esforco esforco) {

    public Minuto(LocalDateTime em, LocalDateTime recebidoEm, Leitura leitura) {
        this(em, recebidoEm, leitura, Esforco.de(leitura.modo(), leitura.ajustado(), leitura.ambiente()));
    }

    public boolean ligado() {
        return Esforco.ligado(leitura.modo());
    }
}

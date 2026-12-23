package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;

import java.time.LocalDateTime;
import java.util.Set;

public record Minuto(LocalDateTime em, LocalDateTime recebidoEm, Leitura leitura, Esforco esforco) {

    private static final Set<String> MODOS_SEM_CONEXAO = Set.of("unavailable", "unknown");

    public Minuto(LocalDateTime em, LocalDateTime recebidoEm, Leitura leitura) {
        this(em, recebidoEm, leitura, Esforco.de(leitura.modo(), leitura.ajustado(), leitura.ambiente()));
    }

    public boolean ligado() {
        return Esforco.ligado(leitura.modo());
    }

    public boolean semConexao() {
        return MODOS_SEM_CONEXAO.contains(leitura.modo());
    }

    public boolean semPotencia() {
        return leitura.potencia() == null && !"off".equals(leitura.modo());
    }
}

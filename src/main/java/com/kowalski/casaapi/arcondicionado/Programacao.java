package com.kowalski.casaapi.arcondicionado;

import java.time.Duration;
import java.time.LocalDateTime;

public record Programacao(String aparelho, LocalDateTime desligarEm, LocalDateTime tentandoDesde, boolean naoDesligou,
                          Integer limiteLigadoHoras) {

    static final Duration ATRASO_MAXIMO = Duration.ofHours(1);
    static final Duration TEMPO_TENTANDO = Duration.ofMinutes(10);
    private static final String DESLIGADO = "off";

    public enum Passo { ESPERAR, DESLIGAR, DESISTIR, ESQUECER }

    Passo passo(String modo, LocalDateTime agora) {
        if (desligarEm == null) return Passo.ESPERAR;
        if (DESLIGADO.equals(modo)) return Passo.ESQUECER;
        if (naoDesligou || agora.isBefore(desligarEm)) return Passo.ESPERAR;
        return aindaTenta(agora) ? Passo.DESLIGAR : Passo.DESISTIR;
    }

    LocalDateTime desligaEm() {
        return naoDesligou ? null : desligarEm;
    }

    LocalDateTime naoDesligouEm() {
        return naoDesligou ? desligarEm : null;
    }

    private boolean aindaTenta(LocalDateTime agora) {
        if (tentandoDesde == null) return !agora.isAfter(desligarEm.plus(ATRASO_MAXIMO));
        return agora.isBefore(tentandoDesde.plus(TEMPO_TENTANDO));
    }
}

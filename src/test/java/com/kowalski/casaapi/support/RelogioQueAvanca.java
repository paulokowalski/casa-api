package com.kowalski.casaapi.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

public class RelogioQueAvanca extends Clock {

    private static final Duration PASSO = Duration.ofSeconds(1);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private Instant agora;

    public RelogioQueAvanca(Instant inicio) {
        this.agora = inicio;
    }

    @Override
    public ZoneId getZone() {
        return FUSO;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        Instant lido = agora;
        agora = agora.plus(PASSO);
        return lido;
    }
}

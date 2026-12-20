package com.kowalski.casaapi.pihole;

public enum TipoDominio {
    PERMITIDO("allow"), BLOQUEADO("deny");

    final String noPihole;

    TipoDominio(String noPihole) {
        this.noPihole = noPihole;
    }

    static TipoDominio doPihole(String valor) {
        return "allow".equals(valor) ? PERMITIDO : BLOQUEADO;
    }
}

package com.kowalski.casaapi.pihole;

public enum FormaDominio {
    EXATO("exact"), REGEX("regex");

    final String noPihole;

    FormaDominio(String noPihole) {
        this.noPihole = noPihole;
    }

    static FormaDominio doPihole(String valor) {
        return "regex".equals(valor) ? REGEX : EXATO;
    }
}

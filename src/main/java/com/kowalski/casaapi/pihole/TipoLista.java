package com.kowalski.casaapi.pihole;

public enum TipoLista {
    BLOQUEIO("block"), PERMISSAO("allow");

    final String noPihole;

    TipoLista(String noPihole) {
        this.noPihole = noPihole;
    }

    static TipoLista doPihole(String valor) {
        return "allow".equals(valor) ? PERMISSAO : BLOQUEIO;
    }
}

package com.kowalski.casaapi.pihole;

public enum SituacaoLista {
    NUNCA_BAIXADA, ATUALIZADA, SEM_MUDANCA, FALHOU_USANDO_COPIA, FALHOU;

    static SituacaoLista doPihole(long codigo) {
        return switch ((int) codigo) {
            case 1 -> ATUALIZADA;
            case 2 -> SEM_MUDANCA;
            case 3 -> FALHOU_USANDO_COPIA;
            case 4 -> FALHOU;
            default -> NUNCA_BAIXADA;
        };
    }
}

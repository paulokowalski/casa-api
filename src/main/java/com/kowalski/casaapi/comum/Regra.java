package com.kowalski.casaapi.comum;

public final class Regra {

    private Regra() {
    }

    public static void exigir(boolean condicao, String mensagem) {
        if (!condicao) throw new RegraDeNegocioException(mensagem);
    }

    public static void exigirTexto(String texto, String mensagem) {
        exigir(texto != null && !texto.isBlank(), mensagem);
    }

    public static void exigirInformado(Object valor, String mensagem) {
        exigir(valor != null, mensagem);
    }
}

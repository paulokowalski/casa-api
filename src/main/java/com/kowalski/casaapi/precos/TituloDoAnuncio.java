package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.Cashback;

import java.math.BigDecimal;
import java.util.regex.Pattern;

record TituloDoAnuncio(String texto, Cashback cashback) {

    private static final Pattern COM_CASHBACK = Pattern.compile(
            "(?<texto>.*) · (?:R\\$ (?<cheio>[\\d.]+,\\d{2}) com )?(?<percentual>\\d+(?:\\.\\d+)?)% de cashback "
                    + "\\(R\\$ (?<valor>[\\d.]+,\\d{2}) de volta\\)");

    static TituloDoAnuncio ler(String gravado, BigDecimal preco) {
        if (gravado == null) return new TituloDoAnuncio(null, null);
        var lido = COM_CASHBACK.matcher(gravado);
        if (!lido.matches()) return new TituloDoAnuncio(gravado, null);
        BigDecimal cheio = lido.group("cheio") == null ? preco : reais(lido.group("cheio"));
        return new TituloDoAnuncio(lido.group("texto"),
                new Cashback(cheio, new BigDecimal(lido.group("percentual")), reais(lido.group("valor"))));
    }

    private static BigDecimal reais(String texto) {
        return new BigDecimal(texto.replace(".", "").replace(',', '.'));
    }
}

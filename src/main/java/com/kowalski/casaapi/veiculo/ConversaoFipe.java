package com.kowalski.casaapi.veiculo;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class ConversaoFipe {

    private static final List<String> MESES = List.of("janeiro", "fevereiro", "marco", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro");
    private static final Pattern MES_POR_EXTENSO = Pattern.compile("^([a-z]+)\\s+de\\s+(\\d{4})$");
    private static final Pattern VALOR = Pattern.compile("^(?:R\\$)?\\s*(\\d{1,3}(?:\\.\\d{3})*|\\d+),(\\d{2})$");
    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");

    private ConversaoFipe() {
    }

    static String mesReferencia(String porExtenso) {
        if (porExtenso == null) throw new IllegalArgumentException("Mês de referência da FIPE vazio");
        String limpo = ACENTOS.matcher(Normalizer.normalize(porExtenso, Normalizer.Form.NFKD)).replaceAll("")
                .toLowerCase(Locale.ROOT).strip();
        var partes = MES_POR_EXTENSO.matcher(limpo);
        int mes = partes.matches() ? MESES.indexOf(partes.group(1)) + 1 : 0;
        if (mes == 0) throw new IllegalArgumentException("Mês de referência da FIPE não reconhecido: " + porExtenso);
        return "%02d/%s".formatted(mes, partes.group(2));
    }

    static BigDecimal valor(String emReais) {
        if (emReais == null) throw new IllegalArgumentException("Valor da FIPE vazio");
        var partes = VALOR.matcher(emReais.replace(' ', ' ').strip());
        if (!partes.matches()) throw new IllegalArgumentException("Valor da FIPE não reconhecido: " + emReais);
        var valor = new BigDecimal(partes.group(1).replace(".", "") + "." + partes.group(2));
        if (valor.signum() <= 0) throw new IllegalArgumentException("Valor da FIPE precisa ser maior que zero: " + emReais);
        return valor;
    }
}

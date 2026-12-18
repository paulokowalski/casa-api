package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class FiltroDeTitulo {

    static final int MAX_TERMOS = 15;
    static final int MAX_LETRAS_TERMO = 80;
    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");
    private static final Pattern ESPACOS = Pattern.compile("\\s+");
    private static final Pattern TAMANHO_SEPARADO = Pattern.compile("\\b(\\d+) (gb|tb)\\b");

    private FiltroDeTitulo() {
    }

    public static List<String> termos(List<String> digitados, String campo) {
        if (digitados == null) return List.of();
        var termos = new LinkedHashSet<String>();
        for (String digitado : digitados) {
            String termo = normalizar(digitado);
            if (termo.isEmpty()) continue;
            if (termo.length() > MAX_LETRAS_TERMO) {
                throw new RegraDeNegocioException(campo + ": cada termo pode ter até " + MAX_LETRAS_TERMO + " letras");
            }
            validarExpressao(termo, campo);
            termos.add(termo);
        }
        if (termos.size() > MAX_TERMOS) {
            throw new RegraDeNegocioException(campo + ": no máximo " + MAX_TERMOS + " termos");
        }
        return List.copyOf(termos);
    }

    static String normalizar(String texto) {
        if (texto == null) return "";
        String semAcento = ACENTOS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFKD)).replaceAll("");
        String minusculo = ESPACOS.matcher(semAcento.toLowerCase(Locale.ROOT).strip()).replaceAll(" ");
        return TAMANHO_SEPARADO.matcher(minusculo).replaceAll("$1$2");
    }

    private static void validarExpressao(String termo, String campo) {
        try {
            Pattern.compile(termo);
        } catch (PatternSyntaxException _) {
            throw new RegraDeNegocioException(campo + ": termo inválido \"" + termo + "\" (confira parênteses e barras)");
        }
    }
}

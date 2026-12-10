package com.kowalski.casaapi.compra;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.regex.Pattern;

record MarcacaoDeCancelamento(int pagas, int totalOriginal, Optional<BigDecimal> valorOriginalGuardado) {

    private static final Pattern MARCACAO =
            Pattern.compile("\\s*\\[CANCELADA (\\d+)/(\\d+)(?: DE (\\d+,\\d{2}))?]\\s*$", Pattern.CASE_INSENSITIVE);

    static Optional<MarcacaoDeCancelamento> ler(String nome) {
        if (nome == null) return Optional.empty();
        var m = MARCACAO.matcher(nome);
        if (!m.find()) return Optional.empty();
        Optional<BigDecimal> valor = Optional.ofNullable(m.group(3)).map(v -> new BigDecimal(v.replace(',', '.')));
        return Optional.of(new MarcacaoDeCancelamento(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), valor));
    }

    BigDecimal valorOriginal(BigDecimal valorAtual, int parcelasAtuais) {
        return valorOriginalGuardado.orElseGet(() -> valorAtual.add(
                valorDaParcela(valorAtual, parcelasAtuais).multiply(BigDecimal.valueOf(totalOriginal - (long) parcelasAtuais))));
    }

    static BigDecimal valorDasPrimeiras(BigDecimal valorOriginal, int totalOriginal, int quantas) {
        return valorOriginal.subtract(valorDaParcela(valorOriginal, totalOriginal).multiply(BigDecimal.valueOf(totalOriginal - (long) quantas)));
    }

    private static BigDecimal valorDaParcela(BigDecimal valor, int parcelas) {
        return valor.divide(BigDecimal.valueOf(parcelas), 2, RoundingMode.DOWN);
    }
}

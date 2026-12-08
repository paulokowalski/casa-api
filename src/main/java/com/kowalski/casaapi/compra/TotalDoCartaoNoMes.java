package com.kowalski.casaapi.compra;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public record TotalDoCartaoNoMes(Integer ano, Integer mes, UUID cartaoId, String cartao, Integer diaVencimento,
                                 BigDecimal total) {

    public YearMonth competencia() {
        return YearMonth.of(ano, mes);
    }

    public TotalDoCartao doCartao() {
        return new TotalDoCartao(cartaoId, cartao, diaVencimento, total);
    }
}

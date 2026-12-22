package com.kowalski.casaapi.compra;

import java.time.LocalDate;
import java.time.YearMonth;

final class PrimeiraFatura {

    private PrimeiraFatura() {
    }

    static YearMonth calcular(LocalDate dataCompra, Integer diaFechamento, Integer diaVencimento) {
        YearMonth mesDaCompra = YearMonth.from(dataCompra);
        if (diaFechamento == null || diaVencimento == null) return mesDaCompra.plusMonths(1);
        int fechaNoDia = Math.min(diaFechamento, mesDaCompra.lengthOfMonth());
        YearMonth fechaEm = dataCompra.getDayOfMonth() < fechaNoDia ? mesDaCompra : mesDaCompra.plusMonths(1);
        return diaVencimento > diaFechamento ? fechaEm : fechaEm.plusMonths(1);
    }
}

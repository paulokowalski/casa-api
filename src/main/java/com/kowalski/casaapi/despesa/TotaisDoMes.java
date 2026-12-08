package com.kowalski.casaapi.despesa;

import java.math.BigDecimal;

record TotaisDoMes(Integer mes, BigDecimal valorMes, BigDecimal comprasParceladas, BigDecimal gastosNoCartao) {

    DespesaResponse resposta() {
        return new DespesaResponse(valorMes, comprasParceladas, gastosNoCartao);
    }
}

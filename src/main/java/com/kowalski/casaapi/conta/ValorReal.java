package com.kowalski.casaapi.conta;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

record ValorReal(UUID conta, LocalDate competencia, BigDecimal valor) {
}

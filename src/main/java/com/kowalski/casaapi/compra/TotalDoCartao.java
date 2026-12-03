package com.kowalski.casaapi.compra;

import java.math.BigDecimal;
import java.util.UUID;

public record TotalDoCartao(UUID cartaoId, String cartao, Integer diaVencimento, BigDecimal total) {
}

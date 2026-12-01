package com.kowalski.casaapi.conta;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Últimas parcelas de uma conta parcelada pagas antes do vencimento")
public record AntecipacaoInput(
        @Schema(description = "Quantas das últimas parcelas foram pagas", example = "5") Integer parcelas,
        @Schema(description = "Quanto foi pago (com o desconto dos juros); vira um gasto pago no mês do pagamento. Vazio = não registra o gasto",
                example = "2350.00") BigDecimal valorPago,
        @Schema(description = "Dia do pagamento (padrão: hoje)", example = "2026-12-01") LocalDate dataPagamento) {
}

package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.Regra;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CompraDeProdutoInput(
        @Schema(description = "Total pago na hora, em reais (no Inter Shop, o preço cheio)", example = "1234.50")
        @NotNull(message = VALOR) @DecimalMin(value = "0.01", message = VALOR) @DecimalMax(value = "1000000", message = VALOR)
        @Digits(integer = 7, fraction = 2, message = VALOR) BigDecimal valorPago,
        @Schema(description = "Opcional", example = "Loja Exemplo")
        @Size(max = 120, message = "A loja pode ter até {max} caracteres") String loja,
        @Schema(description = "Dia da compra: até hoje e de no máximo 1 ano atrás (na edição, só se o dia mudar)", example = "2026-12-20")
        @NotNull(message = "Informe a data da compra") LocalDate compradoEm) {

    static final String VALOR = "O valor pago deve ficar entre 0,01 e 1.000.000, com até 2 casas";
    static final int DIAS_DE_VIGIA = 7;
    private static final int ANOS_PARA_REGISTRAR = 1;

    public CompraDeProdutoInput {
        loja = loja == null || loja.isBlank() ? null : loja.strip();
    }

    void conferir(LocalDate hoje) {
        Regra.exigir(!compradoEm.isAfter(hoje), "A data da compra não pode ser futura");
        Regra.exigir(!compradoEm.isBefore(hoje.minusYears(ANOS_PARA_REGISTRAR)), "Confira o ano da compra");
    }

    LocalDate fimDaVigia() {
        return compradoEm.plusDays(DIAS_DE_VIGIA);
    }
}

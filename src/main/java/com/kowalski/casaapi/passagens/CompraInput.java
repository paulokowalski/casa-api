package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.Regra;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

@Schema(description = "O que foi comprado. O trecho e as datas podem ser diferentes dos da rota.")
public record CompraInput(
        @Schema(description = "Aeroporto de origem (código IATA)", example = "FOR")
        @NotNull(message = ORIGEM) @Pattern(regexp = IATA, message = ORIGEM) String origem,
        @Schema(description = "Aeroporto de destino (código IATA)", example = "GRU")
        @NotNull(message = DESTINO) @Pattern(regexp = IATA, message = DESTINO) String destino,
        @Schema(example = "2027-09-01") @NotNull(message = IDA) LocalDate ida,
        @Schema(description = "Vazia = só ida", example = "2027-09-08") LocalDate volta,
        @Schema(description = "Opcional", example = "Cia Exemplo")
        @Size(max = 200, message = "A companhia pode ter até {max} caracteres") String companhia,
        @Schema(description = "Total pago, em reais", example = "1234.50")
        @NotNull(message = VALOR) @DecimalMin(value = "0.01", message = VALOR) @DecimalMax(value = "1000000", message = VALOR)
        @Digits(integer = 7, fraction = 2, message = VALOR) BigDecimal valorPago) {

    static final String ORIGEM = "Informe a origem com 3 letras (ex.: FOR)";
    static final String DESTINO = "Informe o destino com 3 letras (ex.: GRU)";
    static final String IDA = "Informe a data de ida";
    static final String VALOR = "O valor pago deve ficar entre 0,01 e 1.000.000, com até 2 casas";
    private static final String IATA = "[A-Z]{3}";
    private static final int ANOS_ANTES_DA_COMPRA = 1;
    private static final int ANOS_DEPOIS_DA_COMPRA = 5;
    private static final int DIAS_DE_VIAGEM = 365;

    public CompraInput {
        origem = aeroporto(origem);
        destino = aeroporto(destino);
        companhia = companhia == null || companhia.isBlank() ? null : companhia.strip();
    }

    void conferir(LocalDate diaDaCompra) {
        Regra.exigir(!origem.equals(destino), "Origem e destino não podem ser o mesmo aeroporto");
        Regra.exigir(!ida.isBefore(diaDaCompra.minusYears(ANOS_ANTES_DA_COMPRA))
                && !ida.isAfter(diaDaCompra.plusYears(ANOS_DEPOIS_DA_COMPRA)), "Confira o ano da ida");
        if (volta == null) return;
        Regra.exigir(!volta.isBefore(ida), "A volta não pode ser antes da ida");
        Regra.exigir(!volta.isAfter(ida.plusDays(DIAS_DE_VIAGEM)), "Confira o ano da volta");
    }

    Viagem viagem() {
        return new Viagem(origem, destino, ida, volta);
    }

    private static String aeroporto(String codigo) {
        return codigo == null ? null : codigo.strip().toUpperCase(Locale.ROOT);
    }
}

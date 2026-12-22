package com.kowalski.casaapi.compra;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class PrimeiraFaturaTest {

    @ParameterizedTest(name = "fecha {0}, vence {1}, compra em {2}: fatura de {3}")
    @CsvSource({
            "25, 5, 2026-12-24, 2027-01",
            "25, 5, 2026-12-25, 2027-02",
            "25, 5, 2026-12-27, 2027-02",
            "3, 10, 2026-12-02, 2026-12",
            "3, 10, 2026-12-03, 2027-01",
            "10, 10, 2026-12-09, 2027-01",
            "31, 10, 2027-02-27, 2027-03",
            "31, 10, 2027-02-28, 2027-04",
            "31, 10, 2028-02-28, 2028-03",
            "31, 10, 2028-02-29, 2028-04",
            ", 10, 2026-12-27, 2027-01",
            "25, , 2026-12-27, 2027-01"
    })
    void calculaAFaturaPelosDiasDoCartao(Integer fechamento, Integer vencimento, LocalDate compra, YearMonth fatura) {
        assertThat(PrimeiraFatura.calcular(compra, fechamento, vencimento)).isEqualTo(fatura);
    }
}

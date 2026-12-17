package com.kowalski.casaapi.fatura;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FaturaInputTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<String> mensagens(FaturaInput dados) {
        return VALIDADOR.validate(dados).stream().map(ConstraintViolation::getMessage).toList();
    }

    @Test
    void pagaOuNaoPagaPassam() {
        assertThat(mensagens(new FaturaInput(true, LocalDate.of(2026, 11, 10)))).isEmpty();
        assertThat(mensagens(new FaturaInput(false, null))).isEmpty();
    }

    @Test
    void semDizerSeEstaPagaERecusada() {
        assertThat(mensagens(new FaturaInput(null, LocalDate.of(2026, 11, 10)))).containsExactly("Informe se a fatura está paga");
    }
}

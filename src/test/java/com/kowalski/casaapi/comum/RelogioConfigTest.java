package com.kowalski.casaapi.comum;

import jakarta.validation.Configuration;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.PastOrPresent;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class RelogioConfigTest {

    record ComData(@PastOrPresent LocalDate data) {
    }

    private static Validator validadorCom(Clock relogio) {
        Configuration<?> configuracao = Validation.byDefaultProvider().configure();
        new RelogioConfig().relogioNaValidacao(relogio).customize(configuracao);
        return configuracao.buildValidatorFactory().getValidator();
    }

    @Test
    void validacaoDeDataUsaORelogioDaCasa() {
        Clock natalDe2030 = Clock.fixed(Instant.parse("2030-12-25T12:00:00Z"), RelogioConfig.FUSO_DA_CASA);
        Validator validador = validadorCom(natalDe2030);

        assertThat(validador.validate(new ComData(LocalDate.of(2030, 12, 25)))).isEmpty();
        assertThat(validador.validate(new ComData(LocalDate.of(2030, 12, 26)))).hasSize(1);
    }

    @Test
    void hojeSegueOFusoDaCasaNaViradaDoDia() {
        Clock meiaNoiteEmUtc = Clock.fixed(Instant.parse("2030-12-26T01:00:00Z"), RelogioConfig.FUSO_DA_CASA);
        Validator validador = validadorCom(meiaNoiteEmUtc);

        assertThat(validador.validate(new ComData(LocalDate.of(2030, 12, 25)))).isEmpty();
        assertThat(validador.validate(new ComData(LocalDate.of(2030, 12, 26)))).hasSize(1);
    }
}

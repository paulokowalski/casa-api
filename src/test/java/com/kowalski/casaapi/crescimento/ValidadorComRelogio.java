package com.kowalski.casaapi.crescimento;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public final class ValidadorComRelogio {

    public static final LocalDate HOJE = LocalDate.of(2026, 12, 17);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Validator VALIDADOR = Validation.byDefaultProvider().configure()
            .clockProvider(() -> Clock.fixed(HOJE.atTime(12, 0).atZone(FUSO).toInstant(), FUSO))
            .buildValidatorFactory().getValidator();

    private ValidadorComRelogio() {
    }

    public static List<String> mensagens(Object dados) {
        return VALIDADOR.validate(dados).stream().map(ConstraintViolation::getMessage).toList();
    }
}

package com.kowalski.casaapi.ventilacao;

import com.kowalski.casaapi.ventilacao.VentilacaoResponse.Leitura;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LeituraDaVentilacaoTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<String> mensagens(String tomada) {
        return VALIDADOR.validate(new Leitura(tomada, true, true, 60.0, 40.0, 50.0, null, null, null)).stream()
                .map(ConstraintViolation::getMessage).toList();
    }

    @Test
    void estadosDaTomadaDoHaPassam() {
        for (String tomada : List.of("on", "off", "unavailable", "unknown")) {
            assertThat(mensagens(tomada)).as(tomada).isEmpty();
        }
    }

    @Test
    void tomadaAusenteOuDesconhecidaERecusada() {
        for (String tomada : Arrays.asList(null, "", "ON", "ligada", "on ", "on|off")) {
            assertThat(mensagens(tomada)).as(tomada).containsExactly("tomada deve ser um de [on, off, unavailable, unknown]");
        }
    }
}

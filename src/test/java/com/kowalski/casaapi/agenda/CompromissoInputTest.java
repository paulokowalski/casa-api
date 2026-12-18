package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.CompromissoInput;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CompromissoInputTest {

    static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();
    static final LocalDate DIA = LocalDate.of(2026, 12, 20);

    static List<String> mensagens(CompromissoInput dados) {
        return VALIDADOR.validate(dados).stream().map(ConstraintViolation::getMessage).toList();
    }

    static CompromissoInput compromisso(String titulo, LocalDate data, String local, String observacao) {
        return new CompromissoInput(titulo, data, null, local, observacao, null);
    }

    @Test
    void compromissoComTituloEDataPassa() {
        assertThat(mensagens(compromisso("Dentista", DIA, null, null))).isEmpty();
    }

    @Test
    void semTituloERecusado() {
        assertThat(mensagens(compromisso(null, DIA, null, null))).containsExactly("Informe o que é o compromisso");
        assertThat(mensagens(compromisso("   ", DIA, null, null))).containsExactly("Informe o que é o compromisso");
    }

    @Test
    void semDataERecusado() {
        assertThat(mensagens(compromisso("Dentista", null, null, null))).containsExactly("Informe a data");
    }

    @Test
    void tituloVaiAte100CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(compromisso("  " + "t".repeat(100) + "  ", DIA, null, null))).isEmpty();
        assertThat(compromisso(" Dentista ", DIA, null, null).titulo()).isEqualTo("Dentista");
        assertThat(mensagens(compromisso("t".repeat(101), DIA, null, null)))
                .containsExactly("O título pode ter até 100 caracteres");
    }

    @Test
    void localVaiAte120CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(compromisso("Dentista", DIA, "  " + "l".repeat(120) + "  ", null))).isEmpty();
        assertThat(compromisso("Dentista", DIA, " Clínica ", null).local()).isEqualTo("Clínica");
        assertThat(mensagens(compromisso("Dentista", DIA, "l".repeat(121), null)))
                .containsExactly("O local pode ter até 120 caracteres");
    }

    @Test
    void observacaoVaiAte1000CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(compromisso("Dentista", DIA, null, "  " + "o".repeat(1000) + "  "))).isEmpty();
        assertThat(compromisso("Dentista", DIA, null, " Levar exames ").observacao()).isEqualTo("Levar exames");
        assertThat(mensagens(compromisso("Dentista", DIA, null, "o".repeat(1001))))
                .containsExactly("A observação pode ter até 1000 caracteres");
    }
}

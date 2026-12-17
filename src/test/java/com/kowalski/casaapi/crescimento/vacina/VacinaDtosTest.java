package com.kowalski.casaapi.crescimento.vacina;

import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.VacinaExtraInput;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.VacinaInput;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static com.kowalski.casaapi.crescimento.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.crescimento.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class VacinaDtosTest {

    @Test
    void doseSemNadaOuDeHojePassa() {
        assertThat(mensagens(new VacinaInput(null, null, null))).isEmpty();
        assertThat(mensagens(new VacinaInput(HOJE, "AB123", "UBS Centro"))).isEmpty();
    }

    @Test
    void doseNoFuturoERecusada() {
        assertThat(mensagens(new VacinaInput(HOJE.plusDays(1), null, null))).containsExactly("A data não pode ser no futuro");
    }

    @Test
    void loteVaiAte40ELocalAte80CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new VacinaInput(HOJE, " " + "x".repeat(40) + " ", " " + "y".repeat(80) + " "))).isEmpty();
        assertThat(new VacinaInput(HOJE, " AB1 ", " UBS ").lote()).isEqualTo("AB1");
        assertThat(new VacinaInput(HOJE, " AB1 ", " UBS ").local()).isEqualTo("UBS");
        assertThat(mensagens(new VacinaInput(HOJE, "x".repeat(41), null))).containsExactly("O lote pode ter até 40 caracteres");
        assertThat(mensagens(new VacinaInput(HOJE, null, "y".repeat(81)))).containsExactly("O local pode ter até 80 caracteres");
    }

    @Test
    void extraPrecisaDeNomeAte80CaracteresSemOsEspacosEmVolta() {
        for (String nome : Arrays.asList(null, "", "  ")) {
            assertThat(mensagens(new VacinaExtraInput(nome, HOJE, null, null))).as(String.valueOf(nome))
                    .containsExactly("Informe o nome da vacina");
        }
        assertThat(mensagens(new VacinaExtraInput(" " + "x".repeat(80) + " ", HOJE, null, null))).isEmpty();
        assertThat(new VacinaExtraInput("  Meningocócica B  ", HOJE, null, null).nome()).isEqualTo("Meningocócica B");
        assertThat(mensagens(new VacinaExtraInput("x".repeat(81), HOJE, null, null)))
                .containsExactly("O nome da vacina pode ter até 80 caracteres");
    }

    @Test
    void extraNoFuturoComLoteOuLocalLongoERecusada() {
        assertThat(mensagens(new VacinaExtraInput("Gripe", HOJE.plusDays(1), null, null))).containsExactly("A data não pode ser no futuro");
        assertThat(mensagens(new VacinaExtraInput("Gripe", HOJE, "x".repeat(41), null))).containsExactly("O lote pode ter até 40 caracteres");
        assertThat(mensagens(new VacinaExtraInput("Gripe", HOJE, null, "y".repeat(81)))).containsExactly("O local pode ter até 80 caracteres");
    }
}

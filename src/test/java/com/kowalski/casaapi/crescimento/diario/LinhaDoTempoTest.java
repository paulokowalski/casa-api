package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.medida.Medicao;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;

class LinhaDoTempoTest {

    static Medicao m(String data, Double peso) {
        Medicao m = nova(Medicao.class);
        com(m, "id", UUID.randomUUID());
        com(m, "data", LocalDate.parse(data));
        com(m, "pesoKg", peso);
        return m;
    }

    @Test
    void ganhoComparaComAPesagemAnteriorIgnorandoMedicoesSemPeso() {
        Medicao a = m("2026-01-10", 3.3), semPeso = m("2026-01-20", null), b = m("2026-02-10", 4.25);
        var g = RegrasDoRegistro.ganhos(List.of(b, semPeso, a));
        assertThat(g).doesNotContainKey(a.getId()).doesNotContainKey(semPeso.getId());
        assertThat(g.get(b.getId())).containsExactly(950, 31);
    }

    @Test
    void mesDeVida() {
        Crianca c = nova(Crianca.class);
        com(c, "nascimento", LocalDate.of(2026, 1, 31));
        assertThat(RegrasDoRegistro.mesDeVida(c, LocalDate.of(2026, 2, 27))).isZero();
        assertThat(RegrasDoRegistro.mesDeVida(c, LocalDate.of(2026, 2, 28))).isEqualTo(1);
        assertThat(RegrasDoRegistro.mesDeVida(c, LocalDate.of(2027, 3, 1))).isEqualTo(13);
    }
}

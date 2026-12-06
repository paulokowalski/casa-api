package com.kowalski.casaapi.agenda;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class RepeticaoTest {

    static LocalDate dia(int ano, int mes, int dia) {
        return LocalDate.of(ano, mes, dia);
    }

    @Test
    void semanalTrazAsDatasQueCaemNoPeriodo() {
        assertThat(Repeticao.SEMANAL.ocorrencias(dia(2026, 1, 5), null, dia(2026, 12, 1), dia(2026, 12, 31)))
                .containsExactly(dia(2026, 12, 7), dia(2026, 12, 14), dia(2026, 12, 21), dia(2026, 12, 28));
    }

    @Test
    void mensalNoDia31CaiNoUltimoDiaDosMesesMaisCurtos() {
        assertThat(Repeticao.MENSAL.ocorrencias(dia(2027, 1, 31), null, dia(2027, 1, 1), dia(2027, 4, 30)))
                .containsExactly(dia(2027, 1, 31), dia(2027, 2, 28), dia(2027, 3, 31), dia(2027, 4, 30));
    }

    @Test
    void anualRespeitaOFimDaRepeticao() {
        assertThat(Repeticao.ANUAL.ocorrencias(dia(2020, 3, 10), dia(2027, 3, 10), dia(2026, 1, 1), dia(2030, 12, 31)))
                .containsExactly(dia(2026, 3, 10), dia(2027, 3, 10));
    }

    @Test
    void naoComecaAntesDaPrimeiraData() {
        assertThat(Repeticao.SEMANAL.ocorrencias(dia(2026, 12, 20), null, dia(2026, 12, 1), dia(2026, 12, 31)))
                .containsExactly(dia(2026, 12, 20), dia(2026, 12, 27));
    }

    @Test
    void semRepeticaoSoADataQuandoEstaNoPeriodo() {
        assertThat(Repeticao.NAO.ocorrencias(dia(2026, 12, 20), null, dia(2026, 12, 1), dia(2026, 12, 31)))
                .containsExactly(dia(2026, 12, 20));
        assertThat(Repeticao.NAO.ocorrencias(dia(2027, 1, 2), null, dia(2026, 12, 1), dia(2026, 12, 31))).isEmpty();
    }
}

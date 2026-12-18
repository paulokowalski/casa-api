package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MedicaoTest {

    private static final Instant CRIADA = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant ALTERADA = Instant.parse("2026-12-02T10:00:00Z");
    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);

    @Test
    void novaGuardaQuemCriouEQuando() {
        UUID crianca = UUID.randomUUID();

        Medicao m = Medicao.nova(crianca, 7L, CRIADA);

        assertThat(m.getCriancaId()).isEqualTo(crianca);
        assertThat(m.getCriadoPor()).isEqualTo(7L);
        assertThat(m.getCriadoEm()).isEqualTo(CRIADA);
        assertThat(m.getAtualizadoEm()).isEqualTo(CRIADA);
    }

    @Test
    void registrarGuardaAsMedidasEAHoraDaAlteracao() {
        Medicao m = Medicao.nova(UUID.randomUUID(), 7L, CRIADA);

        m.registrar(DIA, 4.2, 55.0, null, "Depois da mamada", ALTERADA);

        assertThat(m.getData()).isEqualTo(DIA);
        assertThat(m.getPesoKg()).isEqualTo(4.2);
        assertThat(m.getComprimentoCm()).isEqualTo(55.0);
        assertThat(m.getPerimetroCm()).isNull();
        assertThat(m.getObservacao()).isEqualTo("Depois da mamada");
        assertThat(m.getAtualizadoEm()).isEqualTo(ALTERADA);
        assertThat(m.getCriadoEm()).isEqualTo(CRIADA);
    }

    @Test
    void observacaoVaziaViraNula() {
        Medicao m = Medicao.nova(UUID.randomUUID(), 7L, CRIADA);

        m.registrar(DIA, 4.2, null, null, "", ALTERADA);

        assertThat(m.getObservacao()).isNull();
    }

    @Test
    void semNenhumaMedidaRecusa() {
        Medicao m = Medicao.nova(UUID.randomUUID(), 7L, CRIADA);

        assertThatThrownBy(() -> m.registrar(DIA, null, null, null, "nota", ALTERADA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe pelo menos uma medida");
        assertThat(m.getData()).isNull();
    }
}

package com.kowalski.casaapi.crescimento.vacina;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class VacinaAplicadaTest {

    private static final Instant CRIADA = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant ALTERADA = Instant.parse("2026-12-02T10:00:00Z");

    @Test
    void novaGuardaACriancaAVacinaEQuemRegistrou() {
        UUID crianca = UUID.randomUUID();

        VacinaAplicada v = VacinaAplicada.nova(crianca, "bcg", 7L, CRIADA);

        assertThat(v.getCriancaId()).isEqualTo(crianca);
        assertThat(v.getVacinaId()).isEqualTo("bcg");
        assertThat(v.getRegistradoPor()).isEqualTo(7L);
        assertThat(v.getCriadoEm()).isEqualTo(CRIADA);
    }

    @Test
    void registrarAplicacaoGuardaOsDados() {
        VacinaAplicada v = VacinaAplicada.nova(UUID.randomUUID(), "bcg", 7L, CRIADA);

        v.registrarAplicacao("BCG", LocalDate.of(2026, 12, 1), "L123", "UBS Centro", ALTERADA);

        assertThat(v.getNome()).isEqualTo("BCG");
        assertThat(v.getAplicadaEm()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(v.getLote()).isEqualTo("L123");
        assertThat(v.getLocal()).isEqualTo("UBS Centro");
        assertThat(v.getAtualizadoEm()).isEqualTo(ALTERADA);
    }

    @Test
    void loteELocalEmBrancoViramNulos() {
        VacinaAplicada v = VacinaAplicada.nova(UUID.randomUUID(), "bcg", 7L, CRIADA);

        v.registrarAplicacao("BCG", LocalDate.of(2026, 12, 1), "  ", "", ALTERADA);

        assertThat(v.getLote()).isNull();
        assertThat(v.getLocal()).isNull();
    }
}

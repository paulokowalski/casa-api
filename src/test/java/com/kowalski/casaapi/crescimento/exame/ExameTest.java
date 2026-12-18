package com.kowalski.casaapi.crescimento.exame;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ExameTest {

    private static final Instant ENVIADO = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    void enviadoGuardaOArquivoEADescricao() {
        UUID familia = UUID.randomUUID();
        UUID crianca = UUID.randomUUID();

        Exame e = Exame.enviado(familia, crianca, 7L, ENVIADO);
        e.anexar("hemograma.pdf", TipoExame.PDF, "exames/x.pdf", 1024, "abc");
        e.descrever("Hemograma", LocalDate.of(2026, 11, 30), "Em jejum");

        assertThat(e.getFamiliaId()).isEqualTo(familia);
        assertThat(e.getCriancaId()).isEqualTo(crianca);
        assertThat(e.getEnviadoPor()).isEqualTo(7L);
        assertThat(e.getCriadoEm()).isEqualTo(ENVIADO);
        assertThat(e.getNomeArquivo()).isEqualTo("hemograma.pdf");
        assertThat(e.getTipo()).isEqualTo(TipoExame.PDF);
        assertThat(e.getChave()).isEqualTo("exames/x.pdf");
        assertThat(e.getBytes()).isEqualTo(1024L);
        assertThat(e.getSha256()).isEqualTo("abc");
        assertThat(e.getTitulo()).isEqualTo("Hemograma");
        assertThat(e.getData()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(e.getObservacao()).isEqualTo("Em jejum");
    }

    @Test
    void observacaoVaziaViraNula() {
        Exame e = Exame.enviado(UUID.randomUUID(), UUID.randomUUID(), 7L, ENVIADO);

        e.descrever("Hemograma", LocalDate.of(2026, 11, 30), "");

        assertThat(e.getObservacao()).isNull();
    }
}

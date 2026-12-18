package com.kowalski.casaapi.crescimento.diario;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RegistroTest {

    private static final Instant CRIADO = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant ALTERADO = Instant.parse("2026-12-02T10:00:00Z");
    private static final LocalDate CONSULTA = LocalDate.of(2026, 12, 1);
    private static final LocalDate RETORNO = LocalDate.of(2027, 1, 10);

    private static ConteudoDoRegistro consulta(LocalDate retorno) {
        return new ConteudoDoRegistro(CONSULTA, TipoRegistro.CONSULTA, "Tudo bem", "Dra. Ana", retorno, null, null);
    }

    @Test
    void novoGuardaQuemCriouEQuando() {
        UUID crianca = UUID.randomUUID();

        Registro r = Registro.novo(crianca, 7L, CRIADO);

        assertThat(r.getCriancaId()).isEqualTo(crianca);
        assertThat(r.getCriadoPor()).isEqualTo(7L);
        assertThat(r.getCriadoEm()).isEqualTo(CRIADO);
        assertThat(r.getAtualizadoEm()).isEqualTo(CRIADO);
    }

    @Test
    void descreverGuardaOConteudoAMedicaoEAHora() {
        Registro r = Registro.novo(UUID.randomUUID(), 7L, CRIADO);
        UUID medicao = UUID.randomUUID();

        r.descrever(new ConteudoDoRegistro(CONSULTA, TipoRegistro.MOMENTO, "Sorriu", null, null, "primeiro-sorriso", "Sorriso"),
                medicao, ALTERADO);

        assertThat(r.getData()).isEqualTo(CONSULTA);
        assertThat(r.getTipo()).isEqualTo(TipoRegistro.MOMENTO);
        assertThat(r.getTexto()).isEqualTo("Sorriu");
        assertThat(r.getAlbumChave()).isEqualTo("primeiro-sorriso");
        assertThat(r.getAlbumTitulo()).isEqualTo("Sorriso");
        assertThat(r.getMedicaoId()).isEqualTo(medicao);
        assertThat(r.getAtualizadoEm()).isEqualTo(ALTERADO);
    }

    @Test
    void retornoQueMudaVoltaAFicarPendente() {
        Registro r = Registro.novo(UUID.randomUUID(), 7L, CRIADO);
        r.descrever(consulta(RETORNO), null, CRIADO);
        r.marcarRetornoRealizado();

        r.descrever(consulta(RETORNO.plusDays(7)), null, ALTERADO);

        assertThat(r.isRetornoRealizado()).isFalse();
        assertThat(r.getProximaConsulta()).isEqualTo(RETORNO.plusDays(7));
    }

    @Test
    void retornoIgualContinuaRealizado() {
        Registro r = Registro.novo(UUID.randomUUID(), 7L, CRIADO);
        r.descrever(consulta(RETORNO), null, CRIADO);
        r.marcarRetornoRealizado();

        r.descrever(consulta(RETORNO), null, ALTERADO);

        assertThat(r.isRetornoRealizado()).isTrue();
    }
}

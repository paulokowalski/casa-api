package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RelogioConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;

@EnabledIfEnvironmentVariable(named = "HA_E2E_URL", matches = ".+")
class HistoricoHomeAssistantE2ETest {

    private static final GeracaoProperties SENSORES =
            new GeracaoProperties("sensor.energia_teste", "sensor.potencia_teste", "sensor.conferencia_teste");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-01-12T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);

    private static HikariDataSource banco;
    private static FonteGeracaoHomeAssistant fonte;

    @BeforeAll
    static void conectar() {
        banco = new HikariDataSource();
        banco.setJdbcUrl(System.getenv("HA_E2E_URL"));
        banco.setUsername(System.getenv("HA_E2E_USERNAME"));
        banco.setPassword(System.getenv("HA_E2E_PASSWORD"));
        banco.setReadOnly(true);
        fonte = new FonteGeracaoHomeAssistant(new HistoricoHomeAssistant(banco), SENSORES, RELOGIO);
    }

    @AfterAll
    static void fechar() {
        banco.close();
    }

    @Test
    void diaComEstadosUsaAsLeiturasDoSensorEOUltimoTotal() {
        GeracaoDiariaResponse dia = fonte.doDia(LocalDate.of(2026, 1, 10));

        assertThat(dia.geracao()).isEqualTo(21.4);
        assertThat(dia.valores()).extracting(GeracaoResponse::valor, GeracaoResponse::data).containsExactly(
                tuple(1500.0, LocalDateTime.of(2026, 1, 10, 10, 0)),
                tuple(3200.0, LocalDateTime.of(2026, 1, 10, 12, 0)));
    }

    @Test
    void diaJaLimpoDosEstadosUsaAsEstatisticasPorHora() {
        GeracaoDiariaResponse dia = fonte.doDia(LocalDate.of(2026, 1, 9));

        assertThat(dia.geracao()).isEqualTo(12.3);
        assertThat(dia.valores()).extracting(GeracaoResponse::valor, GeracaoResponse::data)
                .containsExactly(tuple(2000.0, LocalDateTime.of(2026, 1, 9, 12, 0)));
    }

    @Test
    void totaisDoMesPegamAUltimaHoraDeCadaDia() {
        assertThat(fonte.totaisPorDia(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)))
                .containsExactly(entry(LocalDate.of(2026, 1, 9), 12.3), entry(LocalDate.of(2026, 1, 10), 21.4));
    }

    @Test
    void potenciaPorHoraVemSoDoSensorDaGeracao() {
        assertThat(fonte.potenciaPorHora(LocalDate.of(2026, 1, 9), LocalDate.of(2026, 1, 10)))
                .containsExactly(entry(LocalDateTime.of(2026, 1, 9, 12, 0), 2000.0));
    }

    @Test
    void diaSemNadaVoltaVazio() {
        GeracaoDiariaResponse dia = fonte.doDia(LocalDate.of(2026, 3, 1));

        assertThat(dia.valores()).isEmpty();
        assertThat(dia.geracao()).isNull();
    }
}

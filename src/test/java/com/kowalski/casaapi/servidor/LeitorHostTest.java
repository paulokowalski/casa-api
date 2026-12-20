package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.MonitorProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LeitorHostTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-15T13:04:00Z"), ZoneId.of("America/Sao_Paulo"));

    private static LeitorHost leitor(Path arquivo) {
        return new LeitorHost(new MonitorProperties(true, null, null, null, null, null, null, arquivo.toString(), null), RELOGIO);
    }

    @Test
    void arquivoQueNaoExisteNaoTemLeitura(@TempDir Path dir) {
        LeitorHost leitor = leitor(dir.resolve("host.json"));

        assertThat(leitor.ler()).isEmpty();
        assertThat(leitor.lerParaTela()).isEmpty();
    }

    @Test
    void arquivoQuebradoNaoTemLeitura(@TempDir Path dir) throws IOException {
        Path arquivo = Files.writeString(dir.resolve("host.json"), "{ quebrado");

        assertThat(leitor(arquivo).ler()).isEmpty();
    }

    @Test
    void telaMarcaSeALeituraEstaDesatualizada(@TempDir Path dir) throws IOException {
        Path arquivo = Files.writeString(dir.resolve("host.json"), "{\"lidoEm\":\"2026-11-15T10:03:00-03:00\"}");

        assertThat(leitor(arquivo).ler()).hasValueSatisfying(h -> assertThat(h).containsKey("lidoEm"));
        assertThat(leitor(arquivo).lerParaTela())
                .hasValueSatisfying(h -> assertThat(h).containsEntry("desatualizado", false));
    }

    @Test
    void dataEmTextoInvalidoFicaSemData() {
        assertThat(LeitorHost.data("2026-11-15T10:03:00-03:00")).contains(java.time.OffsetDateTime.parse("2026-11-15T10:03:00-03:00"));
        assertThat(LeitorHost.data("ontem")).isEmpty();
        assertThat(LeitorHost.data(null)).isEmpty();
    }

    @Test
    void caminhoSegueOsMapasEFicaSemValorQuandoUmPassoNaoEMapa() {
        Map<String, Object> json = Map.of("backup", Map.of("ultimaExecucao", Map.of("sucesso", true)), "texto", "x");

        assertThat(LeitorHost.em(json, "backup", "ultimaExecucao", "sucesso")).isEqualTo(true);
        assertThat(LeitorHost.em(json, "texto", "sucesso")).isNull();
        assertThat(LeitorHost.em(json, "naoExiste", "sucesso")).isNull();
    }
}

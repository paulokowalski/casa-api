package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.MonitorProperties;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LeitorContainersTest {

    @Test
    void desligadoSemUrl() {
        var leitor = new LeitorContainers(new MonitorProperties(null, null, null, null, null, null, null, null, null, null));
        assertThat(leitor.habilitado()).isFalse();
        assertThat(leitor.nomesPorId()).isEmpty();
    }

    @Test
    void nomePeloIdSemABarra() {
        assertThat(LeitorContainers.nomesPorId(List.of(
                Map.of("Id", "abc", "Names", List.of("/casa-api")),
                Map.of("Id", "def", "Names", List.of()),
                Map.of("Names", List.of("/sem-id")))))
                .containsExactlyInAnyOrderEntriesOf(Map.of("abc", "casa-api", "def", "?"));
        assertThat(LeitorContainers.nomesPorId(null)).isEmpty();
    }
}

package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProcessosServiceTest {

    private final LeitorProcessos leitor = mock(LeitorProcessos.class);
    private final LeitorHost host = mock(LeitorHost.class);
    private final ProcessosService service = new ProcessosService(leitor, host,
            Clock.fixed(Instant.parse("2026-12-02T13:00:00Z"), ZoneId.of("America/Sao_Paulo")));

    @BeforeEach
    void ligar() {
        when(leitor.habilitado()).thenReturn(true);
        when(leitor.usuarios()).thenReturn(Map.of());
        when(host.habilitado()).thenReturn(false);
    }

    @Test
    void leituraDesligadaResponde503() {
        when(leitor.habilitado()).thenReturn(false);

        assertThatThrownBy(service::agora).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void falhaNaLeituraDoProcVira503() {
        when(leitor.ler()).thenThrow(new IllegalStateException("/proc/stat sem linhas de CPU"));

        assertThatThrownBy(service::agora).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void reaproveitaARespostaPedidaHaMenosDeUmSegundo() {
        when(leitor.ler()).thenAnswer(_ -> amostra(System.nanoTime()));

        ServidorProcessosResponse primeira = service.agora();
        ServidorProcessosResponse segunda = service.agora();

        assertThat(segunda).isSameAs(primeira);
        verify(leitor, times(2)).ler();
    }

    @Test
    void amostraComMaisDeDezSegundosGanhaUmaLeituraNovaDeReferencia() {
        when(leitor.ler()).thenAnswer(_ -> amostra(System.nanoTime() - Duration.ofSeconds(20).toNanos()));

        service.agora();
        service.agora();

        verify(leitor, times(4)).ler();
    }

    private static LeitorProcessos.Amostra amostra(long nanos) {
        return new LeitorProcessos.Amostra(nanos,
                List.of(new LeiturasDoSistema.CpuTempos(100, 50, 0), new LeiturasDoSistema.CpuTempos(100, 50, 0)),
                Map.of("MemTotal", 1000L, "MemAvailable", 500L), List.of(0.1, 0.2, 0.3), 60, List.of());
    }

    @Test
    void containerTemONomeConhecidoOuOIdCurtoEProcessoForaDeContainerFicaSem() {
        String id = "a".repeat(64);
        String outro = "b".repeat(64);

        assertThat(ProcessosService.nomeDoContainer(id, java.util.Map.of(id, "casa-api"))).contains("casa-api");
        assertThat(ProcessosService.nomeDoContainer(outro, java.util.Map.of())).contains("b".repeat(12));
        assertThat(ProcessosService.nomeDoContainer(null, java.util.Map.of())).isEmpty();
    }
}

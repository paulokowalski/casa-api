package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.LeiturasDoSistema.Contadores;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.CpuTempos;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.DiscoContadores;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Instantaneo;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Temperatura;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Trafego;
import com.kowalski.casaapi.config.monitor.MonitorProperties;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ServidorServiceTest {

    static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 7, 10, 30, 15, 987_000_000);
    static final LeiturasDoSistema.Identificacao ID = new LeiturasDoSistema.Identificacao("servidor", "Placa", "6.1");
    static final long MEIO_SEGUNDO = 500_000_000L;

    final ServidorRepository repositorio = mock(ServidorRepository.class);
    final HostRepository hostRepositorio = mock(HostRepository.class);
    final ServidorService service = new ServidorService(mock(LeitorSistema.class), mock(LeitorHost.class), repositorio,
            hostRepositorio, null,
            Clock.fixed(Instant.parse("2026-12-07T13:00:00Z"), ZoneId.of("America/Sao_Paulo")));

    static Instantaneo instantaneo(long memTotal, long memDisponivel, List<Long> mhz) {
        return new Instantaneo(memTotal, memDisponivel, 0, 0, 1.5, 1.0, 0.5, 200, 3600,
                List.of(new Temperatura("cpu", 48.5), new Temperatura("gpu", 52.0)), List.of(), mhz);
    }

    static Contadores contadores(long nanos, CpuTempos cpu, List<CpuTempos> nucleos, Map<String, Trafego> rede,
                                 long lidos, long escritos, Map<String, DiscoContadores> discos, long erros) {
        return new Contadores(nanos, cpu, nucleos, rede, lidos, escritos, discos, erros);
    }

    @Test
    void cpuEmPorcentagemDoTempoEntreAsDuasLeituras() {
        Contadores antes = contadores(0, new CpuTempos(1000, 800, 10),
                List.of(new CpuTempos(100, 50, 0), new CpuTempos(100, 50, 0)), Map.of(), 0, 0, Map.of(), 0);
        Contadores atual = contadores(MEIO_SEGUNDO, new CpuTempos(2000, 1500, 60),
                List.of(new CpuTempos(200, 50, 0), new CpuTempos(200, 150, 0), new CpuTempos(50, 50, 0)), Map.of(), 0, 0, Map.of(), 0);

        ServidorAgoraResponse r = MontagemDoAgora.montar(AGORA, ID, antes, atual, instantaneo(1000, 250, List.of(1800L)));

        assertThat(r.cpu().usoPct()).isEqualTo(30.0);
        assertThat(r.cpu().iowaitPct()).isEqualTo(5.0);
        assertThat(r.cpu().nucleos()).hasSize(2);
        assertThat(r.cpu().nucleos().get(0).usoPct()).isEqualTo(100.0);
        assertThat(r.cpu().nucleos().get(0).mhz()).isEqualTo(1800L);
        assertThat(r.cpu().nucleos().get(1).usoPct()).isZero();
        assertThat(r.cpu().nucleos().get(1).mhz()).isNull();
    }

    @Test
    void redeEDiscoEmBytesPorSegundo() {
        Contadores antes = contadores(0, new CpuTempos(0, 0, 0), List.of(),
                Map.of("eth0", new Trafego(1000, 2000), "lo", new Trafego(10_000, 0)), 0, 500, Map.of(), 0);
        Contadores atual = contadores(MEIO_SEGUNDO, new CpuTempos(0, 0, 0), List.of(),
                Map.of("eth0", new Trafego(6000, 2500), "lo", new Trafego(0, 0), "wlan0", new Trafego(99, 99)), 100_000, 100, Map.of(), 0);

        ServidorAgoraResponse r = MontagemDoAgora.montar(AGORA, ID, antes, atual, instantaneo(1000, 250, List.of()));

        Map<String, ServidorAgoraResponse.Rede> rede = r.rede().stream()
                .collect(java.util.stream.Collectors.toMap(ServidorAgoraResponse.Rede::interfaceRede, x -> x));
        assertThat(rede).containsOnlyKeys("eth0", "lo");
        assertThat(rede.get("eth0").recebidaBps()).isEqualTo(10_000);
        assertThat(rede.get("eth0").enviadaBps()).isEqualTo(1000);
        assertThat(rede.get("lo").recebidaBps()).isZero();
        assertThat(r.discoIo().leituraBps()).isEqualTo(200_000);
        assertThat(r.discoIo().escritaBps()).isZero();
        assertThat(r.cpu().usoPct()).isZero();
    }

    @Test
    void ocupacaoELatenciaDosDiscos() {
        Contadores antes = contadores(0, new CpuTempos(0, 0, 0), List.of(), Map.of(), 0, 0,
                Map.of("sda", new DiscoContadores(100, 1000, 0)), 10);
        Contadores atual = contadores(MEIO_SEGUNDO, new CpuTempos(0, 0, 0), List.of(), Map.of(), 0, 0,
                Map.of("sda", new DiscoContadores(150, 1100, 250), "sdb", new DiscoContadores(5, 5, 5)), 13);

        ServidorAgoraResponse r = MontagemDoAgora.montar(AGORA, ID, antes, atual, instantaneo(1000, 250, List.of()));

        assertThat(r.discosAtividade()).hasSize(1);
        assertThat(r.discosAtividade().getFirst().disco()).isEqualTo("sda");
        assertThat(r.discosAtividade().getFirst().ocupacaoPct()).isEqualTo(50.0);
        assertThat(r.discosAtividade().getFirst().latenciaMs()).isEqualTo(2.0);
        assertThat(r.discoLatenciaMs()).isEqualTo(2.0);
        assertThat(r.redeErros()).isEqualTo(3);
    }

    @Test
    void contadorQueZerouNaoDaErroNegativo() {
        Contadores antes = contadores(0, new CpuTempos(0, 0, 0), List.of(), Map.of(), 0, 0, Map.of(), 10);
        Contadores atual = contadores(MEIO_SEGUNDO, new CpuTempos(0, 0, 0), List.of(), Map.of(), 0, 0, Map.of(), 7);

        assertThat(MontagemDoAgora.montar(AGORA, ID, antes, atual, instantaneo(1000, 250, List.of())).redeErros()).isZero();
    }

    @Test
    void leiturasNoMesmoInstanteNaoDividemPorZero() {
        Contadores antes = contadores(5, new CpuTempos(0, 0, 0), List.of(), Map.of("eth0", new Trafego(0, 0)), 0, 0, Map.of(), 0);
        Contadores atual = contadores(5, new CpuTempos(0, 0, 0), List.of(), Map.of("eth0", new Trafego(1, 0)), 0, 0, Map.of(), 0);

        ServidorAgoraResponse r = MontagemDoAgora.montar(AGORA, ID, antes, atual, instantaneo(1000, 250, List.of()));

        assertThat(r.rede().getFirst().recebidaBps()).isEqualTo(1000);
    }

    @Test
    void memoriaTemperaturaEIdentificacao() {
        Contadores c = contadores(0, new CpuTempos(0, 0, 0), List.of(), Map.of(), 0, 0, Map.of(), 0);

        ServidorAgoraResponse r = MontagemDoAgora.montar(AGORA, ID, c, c, instantaneo(3000, 2000, List.of()));

        assertThat(r.memoria().usada()).isEqualTo(1000);
        assertThat(r.memoria().pct()).isEqualTo(33.3);
        assertThat(r.temperaturaMax()).isEqualTo(52.0);
        assertThat(r.lidoEm()).isEqualTo(LocalDateTime.of(2026, 12, 7, 10, 30, 15));
        assertThat(r.host()).isEqualTo("servidor");
        assertThat(r.carga().processos()).isEqualTo(200);
    }

    @Test
    void discosForaDoArEConferenciaChegamNaResposta() {
        Contadores c = contadores(0, new CpuTempos(0, 0, 0), List.of(), Map.of(), 0, 0, Map.of(), 0);

        ServidorAgoraResponse semConferir = MontagemDoAgora.montar(AGORA, ID, c, c, comDiscosForaDoAr(List.of(), false));
        ServidorAgoraResponse comFalta = MontagemDoAgora.montar(AGORA, ID, c, c,
                comDiscosForaDoAr(List.of(new LeiturasDoSistema.DiscoForaDoAr("Mídia", "/mnt/teste")), true));

        assertThat(semConferir.discosConferidos()).isFalse();
        assertThat(semConferir.discosForaDoAr()).isEmpty();
        assertThat(comFalta.discosConferidos()).isTrue();
        assertThat(comFalta.discosForaDoAr()).containsExactly(new ServidorAgoraResponse.DiscoForaDoAr("Mídia", "/mnt/teste"));
    }

    private static Instantaneo comDiscosForaDoAr(List<LeiturasDoSistema.DiscoForaDoAr> fora, boolean conferidos) {
        return new Instantaneo(1000, 500, 0, 0, 1, 1, 1, 10, 60, List.of(), List.of(), List.of(),
                new LeiturasDoSistema.Pressao(null, null, null, null, null), null, List.of(), fora, conferidos);
    }

    @Test
    void previsaoDosDiscosOlhaOsUltimos30DiasContandoHoje() {
        LocalDate hoje = LocalDate.of(2026, 12, 7);
        when(repositorio.usoDosDiscosPorDia(LocalDate.of(2026, 11, 8).atStartOfDay())).thenReturn(
                java.util.stream.IntStream.range(0, 7).mapToObj(i ->
                        new PrevisaoDosDiscos.Medicao("Mídia", hoje.minusDays(6L - i), 1000, 400 + i * 10L, 40 + i)).toList());

        assertThat(service.previsaoDosDiscos()).containsExactly(new ServidorPrevisaoDiscoResponse("Mídia", 10, 54));
    }

    @Test
    void previsaoComOBancoForaDoArDaServicoIndisponivel() {
        when(repositorio.usoDosDiscosPorDia(any())).thenThrow(new org.springframework.dao.QueryTimeoutException("fora"));

        assertThatThrownBy(service::previsaoDosDiscos)
                .isInstanceOf(com.kowalski.casaapi.comum.ServicoIndisponivelException.class);
    }

    @Test
    void periodoDeConsultaAte366Dias() {
        LocalDate de = LocalDate.of(2026, 1, 1);
        when(repositorio.porDia(any(), any(), any())).thenReturn(List.of());

        assertThat(service.dias(de, de)).isEmpty();
        assertThat(service.dias(de, de.plusDays(365))).isEmpty();
        assertThatThrownBy(() -> service.dias(de, de.plusDays(366))).hasMessage("Consulte no máximo 366 dias por vez");
        assertThatThrownBy(() -> service.dias(de, de.minusDays(1))).hasMessage("A data inicial deve ser anterior ou igual à final");
        assertThatThrownBy(() -> service.eventos(de, de.plusDays(366))).hasMessage("Consulte no máximo 366 dias por vez");
        assertThatThrownBy(() -> service.eventos(de, de.minusDays(1))).hasMessage("A data inicial deve ser anterior ou igual à final");
        verify(repositorio, times(2)).porDia(any(), any(), any());
    }

    @Test
    void diasJuntaOResumoDoHostDoMesmoPeriodo() {
        LocalDate de = LocalDate.of(2026, 12, 1);
        LocalDate ate = LocalDate.of(2026, 12, 3);
        Map<LocalDate, ServidorHostDiaResponse.Resumo> hosts = Map.of();
        when(hostRepositorio.resumoHostPorDia(de.atStartOfDay(), LocalDate.of(2026, 12, 4).atStartOfDay())).thenReturn(hosts);
        when(repositorio.porDia(de.atStartOfDay(), LocalDate.of(2026, 12, 4).atStartOfDay(), hosts)).thenReturn(List.of());

        assertThat(service.dias(de, ate)).isEmpty();

        verify(repositorio).porDia(de.atStartOfDay(), LocalDate.of(2026, 12, 4).atStartOfDay(), hosts);
    }

    @Test
    void coletaQueComecaEnquantoAAnteriorRodaEPulada() throws Exception {
        LeitorSistema leitor = mock(LeitorSistema.class);
        var props = new MonitorProperties(true, null, null, null, null, null, null, null, null);
        var lento = new ServidorService(leitor, mock(LeitorHost.class), repositorio, hostRepositorio, props,
                Clock.fixed(Instant.parse("2026-12-07T13:00:00Z"), ZoneId.of("America/Sao_Paulo")));
        var dentro = new java.util.concurrent.CountDownLatch(1);
        var liberar = new java.util.concurrent.CountDownLatch(1);
        when(leitor.contadores()).thenAnswer(_ -> {
            dentro.countDown();
            liberar.await();
            throw new IllegalStateException("sem leitura");
        });

        Thread primeira = Thread.ofVirtual().start(lento::coletar);
        assertThat(dentro.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
        lento.coletar();
        liberar.countDown();
        primeira.join();

        verify(leitor, times(1)).contadores();
    }
}

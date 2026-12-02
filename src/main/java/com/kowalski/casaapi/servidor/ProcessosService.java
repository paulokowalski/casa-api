package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.comum.MonitorIndisponivelException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class ProcessosService {

    private static final long JIFFIES_POR_SEGUNDO = 100;
    private static final Duration AMOSTRA_VELHA = Duration.ofSeconds(10);
    private static final Duration REUSAR_RESPOSTA = Duration.ofSeconds(1);
    private static final Duration NOMES_DOS_CONTAINERS = Duration.ofSeconds(30);
    private static final long ESPERA_PRIMEIRA_LEITURA_MS = 500;
    private static final int TAMANHO_ID_CURTO = 12;

    private final LeitorProcessos leitor;
    private final LeitorContainers leitorContainers;
    private final Clock relogio;

    private LeitorProcessos.Amostra anterior;
    private ServidorProcessosResponse ultimaResposta;
    private Map<String, String> nomesContainers = Map.of();
    private Long nomesLidosEm;

    public ProcessosService(LeitorProcessos leitor, LeitorContainers leitorContainers, Clock relogio) {
        this.leitor = leitor;
        this.leitorContainers = leitorContainers;
        this.relogio = relogio;
    }

    public synchronized ServidorProcessosResponse agora() {
        if (!leitor.habilitado()) {
            throw new MonitorIndisponivelException("Leitura dos processos do host desligada", null);
        }
        long agora = System.nanoTime();
        if (ultimaResposta != null && agora - anterior.nanos() < REUSAR_RESPOSTA.toNanos()) {
            return ultimaResposta;
        }
        try {
            if (anterior == null || agora - anterior.nanos() > AMOSTRA_VELHA.toNanos()) {
                anterior = leitor.ler();
                Thread.sleep(ESPERA_PRIMEIRA_LEITURA_MS);
            }
            LeitorProcessos.Amostra atual = leitor.ler();
            ultimaResposta = montar(anterior, atual, leitor.usuarios(), nomesDosContainers(),
                    LocalDateTime.now(relogio));
            anterior = atual;
            return ultimaResposta;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MonitorIndisponivelException("Leitura dos processos interrompida", e);
        } catch (RuntimeException e) {
            throw new MonitorIndisponivelException("Não foi possível ler os processos do host", e);
        }
    }

    static ServidorProcessosResponse montar(LeitorProcessos.Amostra antes, LeitorProcessos.Amostra depois,
                                            Map<Integer, String> usuarios, Map<String, String> containers,
                                            LocalDateTime lidoEm) {
        double segundos = Math.max((depois.nanos() - antes.nanos()) / 1e9, 0.001);
        Map<Integer, Long> jiffiesAntes = new HashMap<>();
        antes.processos().forEach(p -> jiffiesAntes.put(p.pid(), p.jiffies()));

        Map<String, Long> mem = depois.memoria();
        long total = mem.getOrDefault("MemTotal", 0L);
        long cache = mem.getOrDefault("Buffers", 0L) + mem.getOrDefault("Cached", 0L)
                + mem.getOrDefault("SReclaimable", 0L);
        long disponivel = mem.getOrDefault("MemAvailable", mem.getOrDefault("MemFree", 0L) + cache);
        long swapTotal = mem.getOrDefault("SwapTotal", 0L);
        long swapUsada = swapTotal - mem.getOrDefault("SwapFree", swapTotal);

        List<ServidorProcessosResponse.Processo> processos = new ArrayList<>();
        int threads = 0;
        int rodando = 0;
        for (LeitorProcessos.Processo p : depois.processos()) {
            long delta = Math.max(p.jiffies() - jiffiesAntes.getOrDefault(p.pid(), p.jiffies()), 0);
            threads += p.threads();
            if ("R".equals(p.estado())) rodando++;
            processos.add(new ServidorProcessosResponse.Processo(p.pid(), p.ppid(),
                    usuarios.getOrDefault(p.uid(), String.valueOf(p.uid())), p.nome(), p.comando(),
                    nomeDoContainer(p.containerId(), containers), p.estado(),
                    arredondar(100.0 * delta / JIFFIES_POR_SEGUNDO / segundos),
                    total > 0 ? arredondar(100.0 * p.memoriaBytes() / total) : 0, p.memoriaBytes(), p.virtualBytes(),
                    p.prioridade(), p.nice(), p.threads(), (double) p.jiffies() / JIFFIES_POR_SEGUNDO, p.kernel()));
        }
        processos.sort(Comparator.comparingDouble(ServidorProcessosResponse.Processo::cpuPct).reversed()
                .thenComparing(Comparator.comparingLong(ServidorProcessosResponse.Processo::memoriaBytes).reversed()));

        List<LeitorSistema.CpuTempos> cpusAntes = antes.cpus();
        List<LeitorSistema.CpuTempos> cpus = depois.cpus();
        List<Double> nucleos = new ArrayList<>();
        for (int i = 1; i < Math.min(cpus.size(), cpusAntes.size()); i++) {
            nucleos.add(arredondar(cpus.get(i).usoPct(cpusAntes.get(i))));
        }
        return new ServidorProcessosResponse(lidoEm, arredondar(cpus.getFirst().usoPct(cpusAntes.getFirst())),
                nucleos, total, Math.max(total - disponivel, 0), cache, swapTotal, Math.max(swapUsada, 0),
                depois.carga(), (long) depois.uptimeSegundos(), processos.size(), threads, rodando, processos);
    }

    private static String nomeDoContainer(String id, Map<String, String> containers) {
        if (id == null) return null;
        return containers.getOrDefault(id, id.substring(0, TAMANHO_ID_CURTO));
    }

    private Map<String, String> nomesDosContainers() {
        long agora = System.nanoTime();
        boolean recente = nomesLidosEm != null && agora - nomesLidosEm < NOMES_DOS_CONTAINERS.toNanos();
        if (!leitorContainers.habilitado() || recente) return nomesContainers;
        try {
            Map<String, String> nomes = new HashMap<>();
            leitorContainers.ler().containers().forEach(c -> nomes.put(c.id(), c.nome()));
            nomesContainers = nomes;
        } catch (RuntimeException e) {
            log.debug("Sem os nomes dos containers: {}", e.getMessage());
        }
        nomesLidosEm = agora;
        return nomesContainers;
    }

    private static double arredondar(double valor) {
        return Math.round(valor * 10) / 10.0;
    }
}

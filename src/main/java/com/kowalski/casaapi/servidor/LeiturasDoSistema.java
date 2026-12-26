package com.kowalski.casaapi.servidor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class LeiturasDoSistema {

    private LeiturasDoSistema() {
    }

    public record CpuTempos(long total, long ocioso, long iowait) {
        public double usoPct(CpuTempos antes) {
            long dt = total - antes.total;
            return dt <= 0 ? 0 : FormatoProc.limitar(100.0 * (dt - (ocioso - antes.ocioso)) / dt);
        }

        public double iowaitPct(CpuTempos antes) {
            long dt = total - antes.total;
            return dt <= 0 ? 0 : FormatoProc.limitar(100.0 * (iowait - antes.iowait) / dt);
        }
    }

    public record Trafego(long recebidos, long enviados) {
    }

    public record DiscoContadores(long operacoes, long msEspera, long msOcupado) {
    }

    public record DiscoAtividade(String disco, double ocupacaoPct, Double latenciaMs) {
    }

    public record Contadores(long nanos, CpuTempos cpu, List<CpuTempos> nucleos, Map<String, Trafego> rede,
                             long discoLidos, long discoEscritos, Map<String, DiscoContadores> discosIo,
                             long redeErros) {

        public Contadores(long nanos, CpuTempos cpu, List<CpuTempos> nucleos, Map<String, Trafego> rede,
                          long discoLidos, long discoEscritos) {
            this(nanos, cpu, nucleos, rede, discoLidos, discoEscritos, Map.of(), 0);
        }

        public double segundosDesde(Contadores antes) {
            return Math.max((nanos - antes.nanos) / 1e9, 0.001);
        }

        public List<DiscoAtividade> atividadeDiscos(Contadores antes) {
            double ms = segundosDesde(antes) * 1000;
            List<DiscoAtividade> lista = new ArrayList<>();
            discosIo.forEach((nome, d) -> {
                DiscoContadores a = antes.discosIo.get(nome);
                if (a == null) return;
                long ops = d.operacoes() - a.operacoes();
                long espera = d.msEspera() - a.msEspera();
                long ocupado = Math.max(d.msOcupado() - a.msOcupado(), 0);
                lista.add(new DiscoAtividade(nome, FormatoProc.limitar(100.0 * ocupado / ms),
                        ops > 0 && espera >= 0 ? (double) espera / ops : null));
            });
            return lista;
        }

        public Double latenciaDiscosMs(Contadores antes) {
            long ops = 0;
            long espera = 0;
            for (var e : discosIo.entrySet()) {
                DiscoContadores a = antes.discosIo.get(e.getKey());
                if (a == null) continue;
                long o = e.getValue().operacoes() - a.operacoes();
                long t = e.getValue().msEspera() - a.msEspera();
                if (o <= 0 || t < 0) continue;
                ops += o;
                espera += t;
            }
            return ops > 0 ? (double) espera / ops : null;
        }

        public Double ocupacaoMaxDiscosPct(Contadores antes) {
            return atividadeDiscos(antes).stream().map(DiscoAtividade::ocupacaoPct).max(Double::compare).orElse(null);
        }

        public long redeErrosDesde(Contadores antes) {
            return Math.max(redeErros - antes.redeErros, 0);
        }
    }

    public record Pressao(Double cpu, Double memoria, Double memoriaTotal, Double io, Double ioTotal) {
    }

    public record Cluster(String nome, List<Integer> nucleos, Long atualMhz, Long maxMhz, Long limiteMhz) {
        public Double limitePct() {
            return maxMhz == null || limiteMhz == null || maxMhz <= 0 ? null : FormatoProc.limitar(100.0 * limiteMhz / maxMhz);
        }
    }

    public record Temperatura(String sensor, double celsius) {
    }

    public record EspacoDisco(String nome, String caminho, long total, long usado, double pct, String dispositivo,
                              String modelo, String tipo, Double temperatura, String estadoTemperatura,
                              SaudeSmart saude) {

        public EspacoDisco(String nome, String caminho, long total, long usado, double pct) {
            this(nome, caminho, total, usado, pct, null, null, null, null, null, null);
        }
    }

    public record DiscoForaDoAr(String nome, String caminho) {
    }

    public record EstadoDosDiscos(List<EspacoDisco> medidos, List<DiscoForaDoAr> foraDoAr, boolean conferidos) {
    }

    public record Instantaneo(long memTotal, long memDisponivel, long swapTotal, long swapLivre,
                              double load1, double load5, double load15, int processos, long uptimeSegundos,
                              List<Temperatura> temperaturas, List<EspacoDisco> discos, List<Long> frequenciasMhz,
                              Pressao pressao, Double gpuPct, List<Cluster> clusters,
                              List<DiscoForaDoAr> discosForaDoAr, boolean discosConferidos) {

        public Instantaneo(long memTotal, long memDisponivel, long swapTotal, long swapLivre,
                           double load1, double load5, double load15, int processos, long uptimeSegundos,
                           List<Temperatura> temperaturas, List<EspacoDisco> discos, List<Long> frequenciasMhz) {
            this(memTotal, memDisponivel, swapTotal, swapLivre, load1, load5, load15, processos, uptimeSegundos,
                    temperaturas, discos, frequenciasMhz, new Pressao(null, null, null, null, null), null, List.of(),
                    List.of(), true);
        }

        public Double cpuLimitePct() {
            return clusters.stream().map(Cluster::limitePct).filter(java.util.Objects::nonNull)
                    .min(Double::compare).orElse(null);
        }

        public long memUsada() {
            return Math.max(memTotal - memDisponivel, 0);
        }

        public long swapUsada() {
            return Math.max(swapTotal - swapLivre, 0);
        }

        public double memPct() {
            return memTotal > 0 ? FormatoProc.limitar(100.0 * memUsada() / memTotal) : 0;
        }

        public double swapPct() {
            return swapTotal > 0 ? FormatoProc.limitar(100.0 * swapUsada() / swapTotal) : 0;
        }

        public Double temperaturaMax() {
            return temperaturas.stream().map(Temperatura::celsius).max(Double::compare).orElse(null);
        }

        public Double temperatura(String... trechos) {
            return temperaturas.stream()
                    .filter(t -> {
                        String s = t.sensor().toLowerCase();
                        for (String trecho : trechos) if (s.contains(trecho)) return true;
                        return false;
                    })
                    .map(Temperatura::celsius).max(Double::compare).orElse(null);
        }
    }

    public record Identificacao(String host, String modelo, String kernel) {
    }
}

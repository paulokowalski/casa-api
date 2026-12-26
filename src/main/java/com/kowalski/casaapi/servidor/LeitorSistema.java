package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.MonitorProperties;
import com.kowalski.casaapi.config.monitor.MonitorProperties.DiscoMonitorado;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.CpuTempos;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Trafego;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Contadores;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Pressao;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Temperatura;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.DiscoForaDoAr;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.EspacoDisco;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.EstadoDosDiscos;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Instantaneo;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.Identificacao;
import com.kowalski.casaapi.servidor.LeituraSmart.ArquivoSmart;
import com.kowalski.casaapi.servidor.LeituraSmart.DiscoSmart;
import com.kowalski.casaapi.servidor.LeituraSmart.MontagemHost;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class LeitorSistema {

    private static final Pattern ZONA_TERMICA = Pattern.compile("thermal_zone(\\d+)");
    private static final List<String> CONTADORES_DE_ERRO = List.of("rx_errors", "tx_errors", "rx_dropped", "tx_dropped");
    private static final String NOME_PADRAO = "servidor";

    private final Path proc;
    private final Path sys;
    private final Path arquivoHostname;
    private final List<DiscoMonitorado> discos;
    private final Path arquivoSmart;
    private final Clock relogio;

    public LeitorSistema(MonitorProperties props, Clock relogio) {
        this.relogio = relogio;
        this.proc = Path.of(props.procPath());
        this.sys = Path.of(props.sysPath());
        this.arquivoHostname = Path.of(props.hostnameArquivo());
        this.discos = props.discosMonitorados();
        this.arquivoSmart = props.smartArquivo() == null ? null : Path.of(props.smartArquivo());
    }

    public Contadores contadores() {
        List<CpuTempos> cpus = FormatoProc.parseStat(ArquivosDoSistema.linhas(proc.resolve("stat")));
        List<String> diskstats = ArquivosDoSistema.linhas(proc.resolve("diskstats"));
        long[] disco = FormatoProc.parseDiskstats(diskstats);
        return new Contadores(System.nanoTime(), cpus.getFirst(), cpus.subList(1, cpus.size()), lerRede(),
                disco[0], disco[1], FormatoProc.parseDiskstatsPorDisco(diskstats), lerErrosRede());
    }

    public Instantaneo instantaneo() {
        Map<String, Long> mem = FormatoProc.parseMeminfo(ArquivosDoSistema.linhas(proc.resolve("meminfo")));
        String[] load = ArquivosDoSistema.texto(proc.resolve("loadavg")).split("\\s+");
        String[] uptime = ArquivosDoSistema.texto(proc.resolve("uptime")).split("\\s+");
        int processos = load.length > 3 && load[3].contains("/") ? Integer.parseInt(load[3].split("/")[1]) : 0;
        EstadoDosDiscos estado = lerDiscos();
        return new Instantaneo(
                mem.getOrDefault("MemTotal", 0L), mem.getOrDefault("MemAvailable", 0L),
                mem.getOrDefault("SwapTotal", 0L), mem.getOrDefault("SwapFree", 0L),
                Double.parseDouble(load[0]), Double.parseDouble(load[1]), Double.parseDouble(load[2]), processos,
                (long) Double.parseDouble(uptime[0]),
                lerTemperaturas(), estado.medidos(), FrequenciasDaCpu.porNucleo(sys), lerPressao(), lerGpu().orElse(null),
                FrequenciasDaCpu.clusters(sys), estado.foraDoAr(), estado.conferidos());
    }

    public Identificacao identificacao() {
        String host = ArquivosDoSistema.textoSeExistir(arquivoHostname).orElseGet(LeitorSistema::nomeDaMaquina);
        String modelo = ArquivosDoSistema.textoSeExistir(proc.resolve("device-tree/model"))
                .or(() -> ArquivosDoSistema.textoSeExistir(sys.resolve("firmware/devicetree/base/model")))
                .or(() -> ArquivosDoSistema.textoSeExistir(sys.resolve("devices/virtual/dmi/id/product_name")))
                .orElse(null);
        return new Identificacao(host, modelo, ArquivosDoSistema.textoSeExistir(proc.resolve("sys/kernel/osrelease")).orElse(null));
    }

    private static String nomeDaMaquina() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (IOException _) {
            return NOME_PADRAO;
        }
    }

    static String nomeSensor(String tipo) {
        return tipo.trim().replaceAll("[-_ ]?thermal$", "");
    }

    private Map<String, Trafego> lerRede() {
        Map<String, Trafego> rede = new LinkedHashMap<>();
        Path dir = sys.resolve("class/net");
        if (!Files.isDirectory(dir)) return rede;
        for (Path iface : ArquivosDoSistema.ordenados(dir)) {
            if (!Files.exists(iface.resolve("device"))) continue;
            Optional<Long> rx = ArquivosDoSistema.numero(iface.resolve("statistics/rx_bytes"));
            Optional<Long> tx = ArquivosDoSistema.numero(iface.resolve("statistics/tx_bytes"));
            if (rx.isPresent() && tx.isPresent()) rede.put(iface.getFileName().toString(), new Trafego(rx.get(), tx.get()));
        }
        return rede;
    }

    private long lerErrosRede() {
        Path dir = sys.resolve("class/net");
        if (!Files.isDirectory(dir)) return 0;
        long total = 0;
        for (Path iface : ArquivosDoSistema.ordenados(dir)) {
            if (!Files.exists(iface.resolve("device"))) continue;
            for (String c : CONTADORES_DE_ERRO) {
                total += ArquivosDoSistema.numero(iface.resolve("statistics/" + c)).orElse(0L);
            }
        }
        return total;
    }

    private Pressao lerPressao() {
        Path dir = proc.resolve("pressure");
        List<String> cpu = ArquivosDoSistema.linhasOuVazio(dir.resolve("cpu"));
        List<String> mem = ArquivosDoSistema.linhasOuVazio(dir.resolve("memory"));
        List<String> io = ArquivosDoSistema.linhasOuVazio(dir.resolve("io"));
        return new Pressao(pressao(cpu, "some"), pressao(mem, "some"), pressao(mem, "full"),
                pressao(io, "some"), pressao(io, "full"));
    }

    private static Double pressao(List<String> linhas, String tipo) {
        return FormatoProc.parsePressao(linhas, tipo).orElse(null);
    }

    private Optional<Double> lerGpu() {
        Path dir = sys.resolve("class/devfreq");
        if (!Files.isDirectory(dir)) return Optional.empty();
        return ArquivosDoSistema.ordenados(dir).stream()
                .filter(d -> d.getFileName().toString().toLowerCase().contains("gpu"))
                .findFirst()
                .flatMap(d -> ArquivosDoSistema.textoSeExistir(d.resolve("load")))
                .flatMap(FormatoProc::parseCargaDevfreq);
    }

    public Optional<Long> bootEpoch() {
        return ArquivosDoSistema.linhasOuVazio(proc.resolve("stat")).stream().filter(linha -> linha.startsWith("btime ")).findFirst()
                .flatMap(linha -> {
                    try {
                        return Optional.of(Long.parseLong(linha.substring(6).trim()));
                    } catch (NumberFormatException _) {
                        return Optional.empty();
                    }
                });
    }

    private List<Temperatura> lerTemperaturas() {
        Path dir = sys.resolve("class/thermal");
        if (!Files.isDirectory(dir)) return List.of();
        List<Temperatura> temps = new ArrayList<>();
        for (Path zona : ArquivosDoSistema.numerados(dir, ZONA_TERMICA)) {
            Optional<String> tipo = ArquivosDoSistema.textoSeExistir(zona.resolve("type"));
            Optional<Long> mili = ArquivosDoSistema.numero(zona.resolve("temp")).filter(t -> t > 0);
            if (tipo.isPresent() && mili.isPresent()) {
                temps.add(new Temperatura(nomeSensor(tipo.get()), Math.round(mili.get() / 100.0) / 10.0));
            }
        }
        return temps;
    }

    private EstadoDosDiscos lerDiscos() {
        ArquivoSmart arquivo = LeituraSmart.lerArquivo(arquivoSmart, OffsetDateTime.now(relogio));
        List<DiscoSmart> smart = arquivo.discos();
        boolean conferidos = !arquivo.montagens().isEmpty();
        List<EspacoDisco> lista = new ArrayList<>();
        List<DiscoForaDoAr> foraDoAr = new ArrayList<>();
        Set<String> medidos = new HashSet<>();
        for (DiscoMonitorado d : discos) {
            Optional<MontagemHost> medida = (conferidos
                    ? MontagemDosDiscos.montagem(arquivo.montagens(), d.caminho()) : MontagemDosDiscos.medirLocal(d.caminho()))
                    .filter(m -> m.total() > 0);
            if (medida.isEmpty()) {
                if (conferidos) foraDoAr.add(new DiscoForaDoAr(d.nome(), d.caminho()));
                continue;
            }
            MontagemHost m = medida.get();
            long total = m.total(), usado = m.usado(), disponivel = m.disponivel();
            if (!medidos.add(m.dispositivo() != null ? m.dispositivo() : total + ":" + usado + ":" + disponivel)) continue;
            double pct = usado + disponivel > 0 ? FormatoProc.limitar(100.0 * usado / (usado + disponivel)) : 0;
            String dispositivo = m.dispositivo();
            Optional<DiscoSmart> s = Optional.ofNullable(dispositivo)
                    .flatMap(dev -> smart.stream().filter(x -> x.dispositivos().contains(dev)).findFirst());
            lista.add(s.map(x -> new EspacoDisco(d.nome(), d.caminho(), total, usado, pct, dispositivo, x.modelo(), x.tipo(),
                            x.temperatura(), x.estado(), x.saude()))
                    .orElseGet(() -> new EspacoDisco(d.nome(), d.caminho(), total, usado, pct, dispositivo, null, null, null, null, null)));
        }
        return new EstadoDosDiscos(lista, foraDoAr, conferidos);
    }

}

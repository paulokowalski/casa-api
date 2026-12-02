package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.ProcessosProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class LeitorProcessos {

    private static final Pattern SO_NUMEROS = Pattern.compile("\\d+");
    private static final Pattern CONTAINER = Pattern.compile("(?:docker-|/docker/)([0-9a-f]{64})");
    private static final Pattern PORTADOR = Pattern.compile("(?i)(\\b(?:bearer|basic)\\s+)\\S+");
    private static final Pattern SEGREDO = Pattern.compile(
            "(?i)((?<![A-Za-z0-9])\\w*?(?:password|passwd|pass|pwd|senha|token|secret|api[-_]?key|apikey"
                    + "|auth|authorization|credentials?)(?:[=:]\\s*|\\s+))\\S+");
    private static final Pattern CREDENCIAL_EM_URL = Pattern.compile("(://[^\\s/:@]+:)[^\\s/@]+@");
    private static final Pattern CLIENTE_DE_BANCO = Pattern.compile("(?i)\\b(?:mysql\\w*|mariadb\\w*|mysqldump)\\b");
    private static final Pattern SENHA_COLADA_NO_P = Pattern.compile("(\\s-p)\\S+");
    private static final int MAX_COMANDO = 400;
    private static final int PID_KTHREADD = 2;

    private final Path proc;
    private final Path passwd;

    public LeitorProcessos(ProcessosProperties props) {
        this.proc = props.procPath() == null ? null : Path.of(props.procPath());
        this.passwd = props.passwdArquivo() == null ? null : Path.of(props.passwdArquivo());
    }

    public boolean habilitado() {
        return proc != null && Files.isDirectory(proc);
    }

    public record Processo(int pid, int ppid, String nome, String estado, long jiffies, long memoriaBytes,
                           long virtualBytes, int prioridade, int nice, int threads, int uid, String containerId,
                           String comando, boolean kernel) {
    }

    public record Amostra(long nanos, List<LeitorSistema.CpuTempos> cpus, Map<String, Long> memoria,
                          List<Double> carga, double uptimeSegundos, List<Processo> processos) {
    }

    public Amostra ler() {
        long nanos = System.nanoTime();
        List<LeitorSistema.CpuTempos> cpus = LeitorSistema.parseStat(linhas(proc.resolve("stat")));
        Map<String, Long> memoria = LeitorSistema.parseMeminfo(linhas(proc.resolve("meminfo")));
        List<Double> carga = parseCarga(texto(proc.resolve("loadavg")));
        double uptime = Double.parseDouble(texto(proc.resolve("uptime")).trim().split("\\s+")[0]);
        List<Processo> processos = new ArrayList<>();
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(proc)) {
            for (Path dir : dirs) {
                String nome = dir.getFileName().toString();
                if (!SO_NUMEROS.matcher(nome).matches()) continue;
                Processo p = lerProcesso(dir, Integer.parseInt(nome));
                if (p != null) processos.add(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Amostra(nanos, cpus, memoria, carga, uptime, processos);
    }

    public Map<Integer, String> usuarios() {
        Map<Integer, String> nomes = new HashMap<>();
        if (passwd == null || !Files.isReadable(passwd)) return nomes;
        for (String linha : linhas(passwd)) {
            String[] p = linha.split(":");
            if (p.length < 3 || !SO_NUMEROS.matcher(p[2]).matches()) continue;
            nomes.putIfAbsent(Integer.parseInt(p[2]), p[0]);
        }
        return nomes;
    }

    private Processo lerProcesso(Path dir, int pid) {
        try {
            String stat = Files.readString(dir.resolve("stat"), StandardCharsets.UTF_8);
            Map<String, String> status = parseStatus(Files.readAllLines(dir.resolve("status"), StandardCharsets.UTF_8));
            String comando = parseCmdline(Files.readAllBytes(dir.resolve("cmdline")));
            String cgroup = Files.readString(dir.resolve("cgroup"), StandardCharsets.UTF_8);
            return montar(pid, stat, status, comando, cgroup);
        } catch (NoSuchFileException _) {
            return null;
        } catch (IOException _) {
            return null;
        }
    }

    static Processo montar(int pid, String stat, Map<String, String> status, String comando, String cgroup) {
        int abre = stat.indexOf('(');
        int fecha = stat.lastIndexOf(')');
        String nome = stat.substring(abre + 1, fecha);
        String[] c = stat.substring(fecha + 2).trim().split("\\s+");
        int ppid = Integer.parseInt(c[1]);
        long jiffies = Long.parseLong(c[11]) + Long.parseLong(c[12]);
        boolean kernel = comando.isEmpty() && (pid == PID_KTHREADD || ppid == PID_KTHREADD);
        return new Processo(pid, ppid, nome, c[0], jiffies, kb(status.get("VmRSS")), kb(status.get("VmSize")),
                Integer.parseInt(c[15]), Integer.parseInt(c[16]), Integer.parseInt(c[17]),
                uid(status.get("Uid")), containerId(cgroup), comando.isEmpty() ? null : comando, kernel);
    }

    static Map<String, String> parseStatus(List<String> linhas) {
        Map<String, String> status = new LinkedHashMap<>();
        for (String linha : linhas) {
            int i = linha.indexOf(':');
            if (i > 0) status.put(linha.substring(0, i), linha.substring(i + 1).trim());
        }
        return status;
    }

    static String parseCmdline(byte[] bytes) {
        String texto = new String(bytes, StandardCharsets.UTF_8).replace('\0', ' ').strip();
        String semSegredo = mascararSegredos(texto);
        return semSegredo.length() > MAX_COMANDO ? semSegredo.substring(0, MAX_COMANDO) + "…" : semSegredo;
    }

    static String mascararSegredos(String comando) {
        String texto = PORTADOR.matcher(comando).replaceAll("$1***");
        texto = SEGREDO.matcher(texto).replaceAll("$1***");
        texto = CREDENCIAL_EM_URL.matcher(texto).replaceAll("$1***@");
        if (CLIENTE_DE_BANCO.matcher(texto).find()) {
            texto = SENHA_COLADA_NO_P.matcher(texto).replaceAll("$1***");
        }
        return texto;
    }

    static String containerId(String cgroup) {
        Matcher m = CONTAINER.matcher(cgroup);
        return m.find() ? m.group(1) : null;
    }

    static List<Double> parseCarga(String loadavg) {
        String[] p = loadavg.trim().split("\\s+");
        return List.of(Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]));
    }

    private static long kb(String valor) {
        if (valor == null) return 0;
        return Long.parseLong(valor.split("\\s+")[0]) * 1024;
    }

    private static int uid(String valor) {
        return valor == null ? -1 : Integer.parseInt(valor.split("\\s+")[0]);
    }

    private static List<String> linhas(Path arquivo) {
        try {
            return Files.readAllLines(arquivo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String texto(Path arquivo) {
        try {
            return Files.readString(arquivo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

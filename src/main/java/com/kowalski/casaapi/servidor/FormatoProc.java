package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.LeiturasDoSistema.CpuTempos;
import com.kowalski.casaapi.servidor.LeiturasDoSistema.DiscoContadores;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class FormatoProc {

    private static final Pattern DISCO_INTEIRO = Pattern.compile("nvme\\d+n\\d+|mmcblk\\d+|sd[a-z]+|vd[a-z]+|hd[a-z]+");
    private static final Pattern MEDIA10 = Pattern.compile("avg10=([0-9.]+)");
    private static final long SETOR = 512;

    private FormatoProc() {
    }

    static List<CpuTempos> parseStat(List<String> linhas) {
        List<CpuTempos> cpus = new ArrayList<>();
        for (String linha : linhas) {
            if (!linha.startsWith("cpu")) continue;
            String[] p = linha.trim().split("\\s+");
            long total = 0;
            for (int i = 1; i <= Math.min(8, p.length - 1); i++) total += Long.parseLong(p[i]);
            long idle = Long.parseLong(p[4]);
            long iowait = p.length > 5 ? Long.parseLong(p[5]) : 0;
            cpus.add(new CpuTempos(total, idle + iowait, iowait));
        }
        if (cpus.isEmpty()) throw new IllegalStateException("/proc/stat sem linhas de CPU");
        return cpus;
    }

    static Map<String, Long> parseMeminfo(List<String> linhas) {
        Map<String, Long> mem = new LinkedHashMap<>();
        for (String linha : linhas) {
            int i = linha.indexOf(':');
            if (i < 0) continue;
            String[] valor = linha.substring(i + 1).trim().split("\\s+");
            long n = Long.parseLong(valor[0]);
            mem.put(linha.substring(0, i), valor.length > 1 && valor[1].equalsIgnoreCase("kB") ? n * 1024 : n);
        }
        return mem;
    }

    static long[] parseDiskstats(List<String> linhas) {
        long lidos = 0;
        long escritos = 0;
        for (String linha : linhas) {
            String[] p = linha.trim().split("\\s+");
            if (p.length < 10 || !DISCO_INTEIRO.matcher(p[2]).matches()) continue;
            lidos += Long.parseLong(p[5]) * SETOR;
            escritos += Long.parseLong(p[9]) * SETOR;
        }
        return new long[]{lidos, escritos};
    }

    static Map<String, DiscoContadores> parseDiskstatsPorDisco(List<String> linhas) {
        Map<String, DiscoContadores> discos = new LinkedHashMap<>();
        for (String linha : linhas) {
            String[] p = linha.trim().split("\\s+");
            if (p.length < 13 || !DISCO_INTEIRO.matcher(p[2]).matches()) continue;
            discos.put(p[2], new DiscoContadores(Long.parseLong(p[3]) + Long.parseLong(p[7]),
                    Long.parseLong(p[6]) + Long.parseLong(p[10]), Long.parseLong(p[12])));
        }
        return discos;
    }

    static Optional<Double> parsePressao(List<String> linhas, String tipo) {
        for (String linha : linhas) {
            if (!linha.startsWith(tipo + " ")) continue;
            Matcher m = MEDIA10.matcher(linha);
            if (m.find()) return Optional.of(Double.parseDouble(m.group(1)));
        }
        return Optional.empty();
    }

    static Optional<Double> parseCargaDevfreq(String texto) {
        int i = texto.indexOf('@');
        try {
            return Optional.of(limitar(Double.parseDouble((i < 0 ? texto : texto.substring(0, i)).trim())));
        } catch (NumberFormatException _) {
            return Optional.empty();
        }
    }

    static double limitar(double pct) {
        return Math.max(0, Math.min(100, pct));
    }
}

package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.LeiturasDoSistema.Cluster;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

final class FrequenciasDaCpu {

    private static final Pattern NUCLEO = Pattern.compile("cpu(\\d+)");
    private static final Pattern POLITICA = Pattern.compile("policy(\\d+)");
    private static final long KHZ_POR_MHZ = 1000;

    private FrequenciasDaCpu() {
    }

    static List<Cluster> clusters(Path sys) {
        Path dir = sys.resolve("devices/system/cpu/cpufreq");
        if (!Files.isDirectory(dir)) return List.of();
        return ArquivosDoSistema.numerados(dir, POLITICA).stream()
                .map(p -> new Cluster(p.getFileName().toString(), nucleosDoCluster(p), mhz(p.resolve("scaling_cur_freq")),
                        mhz(p.resolve("cpuinfo_max_freq")), mhz(p.resolve("scaling_max_freq"))))
                .toList();
    }

    static List<Long> porNucleo(Path sys) {
        Path dir = sys.resolve("devices/system/cpu");
        if (!Files.isDirectory(dir)) return new ArrayList<>();
        List<Long> mhz = new ArrayList<>();
        for (Path n : ArquivosDoSistema.numerados(dir, NUCLEO)) mhz.add(mhz(n.resolve("cpufreq/scaling_cur_freq")));
        return mhz;
    }

    private static List<Integer> nucleosDoCluster(Path politica) {
        return ArquivosDoSistema.textoSeExistir(politica.resolve("related_cpus")).stream()
                .flatMap(texto -> Arrays.stream(texto.split("\\s+")))
                .filter(n -> n.matches("\\d+"))
                .map(Integer::parseInt)
                .toList();
    }

    private static Long mhz(Path arquivoEmKhz) {
        return ArquivosDoSistema.numero(arquivoEmKhz).map(khz -> khz / KHZ_POR_MHZ).orElse(null);
    }
}

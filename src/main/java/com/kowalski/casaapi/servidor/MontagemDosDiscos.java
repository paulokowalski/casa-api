package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.servidor.LeituraSmart.MontagemHost;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

final class MontagemDosDiscos {

    private MontagemDosDiscos() {
    }

    static Optional<MontagemHost> montagem(List<MontagemHost> montagens, String caminho) {
        String alvo = semBarraFinal(caminho);
        return montagens.stream().filter(m -> semBarraFinal(m.ponto()).equals(alvo)).findFirst();
    }

    static String semBarraFinal(String p) {
        return p.length() > 1 && p.endsWith("/") ? p.substring(0, p.length() - 1) : p;
    }

    static Optional<MontagemHost> medirLocal(String caminho) {
        File f = new File(caminho);
        long total = f.getTotalSpace();
        if (total <= 0) return Optional.empty();
        return Optional.of(new MontagemHost(caminho, dispositivo(f.toPath()).orElse(null), total,
                total - f.getFreeSpace(), f.getUsableSpace()));
    }

    static Optional<String> dispositivo(Path caminho) {
        try {
            Object dev = Files.getAttribute(caminho, "unix:dev");
            return dev instanceof Number n ? Optional.of(majorMinor(n.longValue())) : Optional.empty();
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException _) {
            return Optional.empty();
        }
    }

    static String majorMinor(long dev) {
        long major = ((dev >>> 8) & 0xfffL) | ((dev >>> 32) & 0xfffff000L);
        long minor = (dev & 0xffL) | ((dev >>> 12) & 0xffffff00L);
        return major + ":" + minor;
    }
}

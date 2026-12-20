package com.kowalski.casaapi.servidor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class ArquivosDoSistemaTest {

    private static final Pattern ZONA = Pattern.compile("thermal_zone(\\d+)");

    @TempDir
    Path dir;

    @Test
    void numeradosVemNaOrdemDoNumeroESemOsQueNaoCasam() throws IOException {
        for (String nome : new String[]{"thermal_zone10", "thermal_zone2", "thermal_zone1", "cooling_device0", "thermal_zoneX"}) {
            Files.createDirectory(dir.resolve(nome));
        }

        assertThat(ArquivosDoSistema.numerados(dir, ZONA)).extracting(p -> p.getFileName().toString())
                .containsExactly("thermal_zone1", "thermal_zone2", "thermal_zone10");
    }

    @Test
    void pastaQueNaoExisteNaoTemNumerados() {
        assertThat(ArquivosDoSistema.numerados(dir.resolve("nao-existe"), ZONA)).isEmpty();
    }

    @Test
    void numeroLeOValorEFicaVazioQuandoNaoDa() throws IOException {
        Files.writeString(dir.resolve("ok"), "42\n");
        Files.writeString(dir.resolve("texto"), "abc");
        Files.writeString(dir.resolve("vazio"), "\0 \n");

        assertThat(ArquivosDoSistema.numero(dir.resolve("ok"))).contains(42L);
        assertThat(ArquivosDoSistema.numero(dir.resolve("texto"))).isEmpty();
        assertThat(ArquivosDoSistema.numero(dir.resolve("vazio"))).isEmpty();
        assertThat(ArquivosDoSistema.numero(dir.resolve("falta"))).isEmpty();
    }

    @Test
    void textoSeExistirTiraEspacosENulosEFicaVazioSemConteudo() throws IOException {
        Files.writeString(dir.resolve("modelo"), " Orange Pi 5\0\n");
        Files.writeString(dir.resolve("vazio"), "\0 \n");

        assertThat(ArquivosDoSistema.textoSeExistir(dir.resolve("modelo"))).contains("Orange Pi 5");
        assertThat(ArquivosDoSistema.textoSeExistir(dir.resolve("vazio"))).isEmpty();
        assertThat(ArquivosDoSistema.textoSeExistir(dir.resolve("falta"))).isEmpty();
    }
}

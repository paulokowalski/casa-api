package com.kowalski.casaapi.crescimento.foto;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FotoTest {

    private static final Instant ENVIADA = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    void enviadaGuardaOArquivoEOsDadosDaImagem() {
        LocalDateTime tirada = LocalDateTime.of(2026, 11, 30, 9, 0);

        Foto f = Foto.enviada(UUID.randomUUID(), UUID.randomUUID(), 7L, ENVIADA);
        f.arquivar("fam/cri/2026/x", new ProcessadorImagem.ImagemProcessada(Map.of(), 800, 600, tirada), 2048, "abc");

        assertThat(f.getEnviadaPor()).isEqualTo(7L);
        assertThat(f.getCriadaEm()).isEqualTo(ENVIADA);
        assertThat(f.getChave()).isEqualTo("fam/cri/2026/x");
        assertThat(f.getLargura()).isEqualTo(800);
        assertThat(f.getAltura()).isEqualTo(600);
        assertThat(f.getTiradaEm()).isEqualTo(tirada);
        assertThat(f.getBytes()).isEqualTo(2048L);
        assertThat(f.getSha256()).isEqualTo("abc");
    }

    @Test
    void entraESaiDoRegistro() {
        Foto f = Foto.enviada(UUID.randomUUID(), UUID.randomUUID(), 7L, ENVIADA);
        UUID registro = UUID.randomUUID();

        f.colocarNoRegistro(registro, 2);
        assertThat(f.getRegistroId()).isEqualTo(registro);
        assertThat(f.getOrdem()).isEqualTo((short) 2);

        f.tirarDoRegistro();
        assertThat(f.getRegistroId()).isNull();
        assertThat(f.getOrdem()).isNull();
    }
}

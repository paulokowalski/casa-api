package com.kowalski.casaapi.crescimento.album;

import com.kowalski.casaapi.crescimento.album.AlbumDtos.AlbumInput;
import org.junit.jupiter.api.Test;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class AlbumInputTest {

    @Test
    void semNadaOuComDadosValidosPassa() {
        assertThat(mensagens(new AlbumInput(null, null, null, null, null))).isEmpty();
        assertThat(mensagens(new AlbumInput(HOJE, "Na praia", "Primeira praia", 7.35, null))).isEmpty();
    }

    @Test
    void dataNaoPodeSerNoFuturo() {
        assertThat(mensagens(new AlbumInput(HOJE.plusDays(1), null, null, null, null)))
                .containsExactly("A data não pode ser no futuro");
    }

    @Test
    void legendaVaiAte3000CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new AlbumInput(null, "  " + "t".repeat(3000) + "  ", null, null, null))).isEmpty();
        assertThat(new AlbumInput(null, " Na praia ", null, null, null).texto()).isEqualTo("Na praia");
        assertThat(mensagens(new AlbumInput(null, "t".repeat(3001), null, null, null)))
                .containsExactly("O texto pode ter até 3000 caracteres");
    }

    @Test
    void nomeDoMomentoVaiAte50CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new AlbumInput(null, null, "  " + "m".repeat(50) + "  ", null, null))).isEmpty();
        assertThat(new AlbumInput(null, null, " Praia ", null, null).albumTitulo()).isEqualTo("Praia");
        assertThat(mensagens(new AlbumInput(null, null, "m".repeat(51), null, null)))
                .containsExactly("O nome do momento pode ter até 50 caracteres");
    }

    @Test
    void pesoForaDaFaixaERecusado() {
        assertThat(mensagens(new AlbumInput(null, null, null, 7350.0, null)))
                .containsExactly("O peso deve estar em kg, por exemplo 7,35");
    }
}

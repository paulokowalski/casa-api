package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FiltroDeTituloTest {

    @Test
    void termosFicamEmMinusculasSemAcentoESemRepetir() {
        assertThat(FiltroDeTitulo.termos(List.of(" iPhone 17  Pro Max ", "Película", "película", " "), "x"))
                .containsExactly("iphone 17 pro max", "pelicula");
    }

    @Test
    void tamanhoSeparadoDaUnidadeFicaJunto() {
        assertThat(FiltroDeTitulo.termos(List.of("256 GB", "1 TB"), "x")).containsExactly("256gb", "1tb");
    }

    @Test
    void alternativasComBarraVerticalSaoAceitas() {
        assertThat(FiltroDeTitulo.termos(List.of("gta vi|grand theft auto vi"), "x"))
                .containsExactly("gta vi|grand theft auto vi");
    }

    @Test
    void termoQueNaoViraExpressaoEhRecusado() {
        assertThatThrownBy(() -> FiltroDeTitulo.termos(List.of("gta (vi"), "Palavras obrigatórias"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageStartingWith("Palavras obrigatórias: termo inválido");
    }

    @Test
    void listaVaziaOuNulaNaoTemTermos() {
        assertThat(FiltroDeTitulo.termos(null, "x")).isEmpty();
        assertThat(FiltroDeTitulo.termos(Arrays.asList(null, ""), "x")).isEmpty();
    }

    @Test
    void limitaQuantidadeETamanhoDosTermos() {
        List<String> muitos = IntStream.rangeClosed(0, FiltroDeTitulo.MAX_TERMOS).mapToObj(i -> "t" + i).toList();
        assertThatThrownBy(() -> FiltroDeTitulo.termos(muitos, "x")).hasMessageContaining("no máximo");
        assertThatThrownBy(() -> FiltroDeTitulo.termos(List.of("a".repeat(FiltroDeTitulo.MAX_LETRAS_TERMO + 1)), "x"))
                .hasMessageContaining("até");
    }

    @Test
    void tituloEhComparadoSemAcentoSemPontuacaoEComOTamanhoJunto() {
        assertThat(FiltroDeTitulo.normalizarTitulo("  Película p/ Console™ (256 GB) · Edição-Especial "))
                .isEqualTo("pelicula p consoletm 256gb edicao especial");
    }

    @Test
    void palavrasDoTituloNaoRepetemEDescartamLetraSolta() {
        assertThat(FiltroDeTitulo.palavras("Console S, console 1 TB - Vitrine e usado"))
                .containsExactly("console", "1tb", "vitrine", "usado");
        assertThat(FiltroDeTitulo.palavras(" - ")).isEmpty();
    }
}

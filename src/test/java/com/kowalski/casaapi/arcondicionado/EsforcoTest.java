package com.kowalski.casaapi.arcondicionado;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class EsforcoTest {

    @Test
    void desligadoNaoTemEsforco() {
        assertThat(Esforco.de("off", 23.0, 27.0)).isEqualTo(Esforco.DESLIGADO);
    }

    @ParameterizedTest
    @CsvSource({"unavailable", "unknown", "qualquer"})
    void foraDoArOuModoDesconhecidoFicaSemDados(String modo) {
        assertThat(Esforco.de(modo, 23.0, 25.0)).isEqualTo(Esforco.SEM_DADOS);
    }

    @Test
    void semModoFicaSemDados() {
        assertThat(Esforco.de(null, 23.0, 25.0)).isEqualTo(Esforco.SEM_DADOS);
    }

    @Test
    void ligadoSemTemperaturaFicaSemDados() {
        assertThat(Esforco.de("cool", null, 25.0)).isEqualTo(Esforco.SEM_DADOS);
        assertThat(Esforco.de("cool", 23.0, null)).isEqualTo(Esforco.SEM_DADOS);
    }

    @Test
    void soVentiladorNaoLigaOCompressor() {
        assertThat(Esforco.de("fan_only", 23.0, 27.0)).isEqualTo(Esforco.BAIXO);
    }

    @ParameterizedTest
    @CsvSource({
            "cool, 23, 25.0, MAXIMO",
            "cool, 23, 24.5, MAXIMO",
            "cool, 23, 24.4, MEDIO",
            "cool, 23, 23.5, MEDIO",
            "cool, 23, 23.4, BAIXO",
            "cool, 23, 21.0, BAIXO",
            "dry, 23, 25.0, MAXIMO",
            "heat, 25, 23.0, MAXIMO",
            "heat, 25, 27.0, BAIXO",
            "auto, 23, 21.0, MAXIMO",
            "heat_cool, 23, 25.0, MAXIMO",
            "auto, 23, 23.2, BAIXO"})
    void esforcoVemDaDistanciaEntreAmbienteEAjustado(String modo, double ajustado, double ambiente, Esforco esperado) {
        assertThat(Esforco.de(modo, ajustado, ambiente)).isEqualTo(esperado);
    }

    @Test
    void sabeQuaisModosContamComoLigado() {
        assertThat(Esforco.ligado("cool")).isTrue();
        assertThat(Esforco.ligado("fan_only")).isTrue();
        assertThat(Esforco.ligado("off")).isFalse();
        assertThat(Esforco.ligado("unavailable")).isFalse();
        assertThat(Esforco.ligado(null)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            "1600, 1600, MAXIMO",
            "1280, 1600, MAXIMO",
            "1279, 1600, MEDIO",
            "640, 1600, MEDIO",
            "639, 1600, BAIXO",
            "2000, 1600, MAXIMO",
    })
    void comReferenciaOEsforcoEAParteDaPotencia(double potencia, double referencia, Esforco esperado) {
        assertThat(Esforco.de("cool", 24.0, 24.0, potencia, referencia)).isEqualTo(esperado);
    }

    @Test
    void comReferenciaAPotenciaVenceATemperatura() {
        assertThat(Esforco.de("cool", 23.0, 27.0, 300.0, 1600.0)).isEqualTo(Esforco.BAIXO);
    }

    @Test
    void semReferenciaOuSemPotenciaVaiPelaTemperatura() {
        assertThat(Esforco.de("cool", 23.0, 25.0, 300.0, null)).isEqualTo(Esforco.MAXIMO);
        assertThat(Esforco.de("cool", 23.0, 25.0, null, 1600.0)).isEqualTo(Esforco.MAXIMO);
    }

    @Test
    void desligadoSoVentiladorEForaDoArNaoOlhamAPotencia() {
        assertThat(Esforco.de("off", 24.0, 24.0, 1500.0, 1600.0)).isEqualTo(Esforco.DESLIGADO);
        assertThat(Esforco.de("fan_only", 24.0, 24.0, 1500.0, 1600.0)).isEqualTo(Esforco.BAIXO);
        assertThat(Esforco.de("unavailable", 24.0, 24.0, 1500.0, 1600.0)).isEqualTo(Esforco.SEM_DADOS);
    }
}

package com.kowalski.casaapi.geracao;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "geracao")
public record GeracaoProperties(String sensorEnergia, String sensorPotencia, String sensorEnergiaConferencia) {

    public GeracaoProperties {
        sensorEnergia = vazio(sensorEnergia) ? "sensor.yedud82017_energia_hoje" : sensorEnergia.strip();
        sensorPotencia = vazio(sensorPotencia) ? "sensor.yedud82017_potencia_de_saida" : sensorPotencia.strip();
        sensorEnergiaConferencia = vazio(sensorEnergiaConferencia) ? "sensor.phkowalski_total_energia_hoje"
                : sensorEnergiaConferencia.strip();
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }
}

package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.config.homeassistant.BancoHomeAssistant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Slf4j
@Configuration
@EnableConfigurationProperties(GeracaoProperties.class)
public class GeracaoConfig {

    @Bean
    FonteGeracaoHomeAssistant fonteGeracaoHomeAssistant(GeracaoProperties sensores,
                                                       BancoHomeAssistant banco,
                                                       Clock relogio) {
        log.info("Geração solar lida do histórico do Home Assistant ({} e {})", sensores.sensorEnergia(), sensores.sensorPotencia());
        return new FonteGeracaoHomeAssistant(new HistoricoHomeAssistant(banco.dataSource()), sensores, relogio);
    }
}

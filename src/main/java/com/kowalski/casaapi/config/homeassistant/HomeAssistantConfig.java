package com.kowalski.casaapi.config.homeassistant;

import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@EnableConfigurationProperties(HomeAssistantProperties.class)
public class HomeAssistantConfig {

    @Bean
    public BancoHomeAssistant bancoHomeAssistant(HomeAssistantProperties props) {
        if (!props.configurado())
            log.warn("HA_DATASOURCE_URL vazia: geração solar responde 503 até configurar o histórico do Home Assistant");
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName("home-assistant");
        ds.setDriverClassName("org.mariadb.jdbc.Driver");
        ds.setJdbcUrl(props.datasource().url());
        ds.setUsername(props.datasource().username());
        ds.setPassword(props.datasource().password());
        ds.setReadOnly(true);
        ds.setMaximumPoolSize(4);
        ds.setMinimumIdle(0);
        ds.setConnectionTimeout(5_000);
        ds.setIdleTimeout(120_000);
        return new BancoHomeAssistant(ds);
    }
}

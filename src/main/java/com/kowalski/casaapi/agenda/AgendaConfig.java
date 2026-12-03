package com.kowalski.casaapi.agenda;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({TelegramProperties.class, GoogleProperties.class})
public class AgendaConfig {
}

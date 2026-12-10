package com.kowalski.casaapi.agenda;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;

@Slf4j
@Component
@EnableConfigurationProperties(TelegramProperties.class)
public class Telegram {

    private static final Duration ESPERA = Duration.ofSeconds(10);

    private final TelegramProperties props;
    private final RestClient http;

    public Telegram(TelegramProperties props) {
        this.props = props;
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(ESPERA);
        fabrica.setReadTimeout(ESPERA);
        this.http = RestClient.builder().baseUrl("https://api.telegram.org").requestFactory(fabrica).build();
    }

    public boolean disponivel() {
        return props.configurado();
    }

    public boolean enviar(String chatId, String texto) {
        if (!disponivel() || chatId == null) return false;
        try {
            http.post().uri("/bot{token}/sendMessage", props.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("chat_id", chatId, "text", texto))
                    .retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            log.warn("Agenda: falha ao enviar alerta pelo Telegram ({})", e.getClass().getSimpleName());
            return false;
        }
    }
}

package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.homeassistant.HomeAssistantProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Manda comandos aos ares pela API REST do Home Assistant (serviços climate.*). */
@Component
public class ControleDoAr {

    private static final Pattern APARELHO = Pattern.compile("climate\\.[a-z0-9_]{1,90}");
    private static final Set<String> MODOS = Set.of("cool", "heat", "dry", "fan_only", "heat_cool", "auto");
    private static final double TEMPERATURA_MINIMA = 16;
    private static final double TEMPERATURA_MAXIMA = 30;

    private final RestClient http;

    public ControleDoAr(HomeAssistantProperties props) {
        if (!props.temApi()) {
            this.http = null;
            return;
        }
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        // o HA só responde depois que a integração (ex.: nuvem da LG ThinQ, ~15 s) termina o comando
        fabrica.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().baseUrl(props.url().strip().replaceAll("/+$", "")).requestFactory(fabrica)
                .defaultHeader("Authorization", "Bearer " + props.token().strip()).build();
    }

    public void enviar(Comando c) {
        Assert.isTrue(c.aparelho() != null && APARELHO.matcher(c.aparelho()).matches(), "Aparelho inválido");
        Assert.notNull(c.acao(), "Informe a ação: LIGAR, DESLIGAR, TEMPERATURA ou MODO");
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("entity_id", c.aparelho());
        String servico = switch (c.acao()) {
            case LIGAR -> "turn_on";
            case DESLIGAR -> "turn_off";
            case TEMPERATURA -> {
                Assert.isTrue(c.temperatura() != null && c.temperatura() >= TEMPERATURA_MINIMA
                        && c.temperatura() <= TEMPERATURA_MAXIMA, "Temperatura deve ficar entre 16 e 30 °C");
                corpo.put("temperature", c.temperatura());
                yield "set_temperature";
            }
            case MODO -> {
                Assert.isTrue(c.modo() != null && MODOS.contains(c.modo()), "Modo deve ser um de " + MODOS);
                corpo.put("hvac_mode", c.modo());
                yield "set_hvac_mode";
            }
        };
        if (http == null) {
            throw new ServicoIndisponivelException("Controle dos ares desligado: configure HA_URL e HA_TOKEN", null);
        }
        try {
            http.post().uri("/api/services/climate/{servico}", servico).contentType(MediaType.APPLICATION_JSON)
                    .body(corpo).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
            throw new ServicoIndisponivelException("O Home Assistant recusou o token (HA_TOKEN)", e);
        } catch (HttpClientErrorException e) {
            throw new IllegalArgumentException("O ar não aceitou esse comando", e);
        } catch (HttpServerErrorException e) {
            throw new ServicoIndisponivelException(
                    "O Home Assistant não conseguiu falar com o ar; tente de novo ou veja o aparelho no app do fabricante", e);
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("Home Assistant indisponível no momento", e);
        }
    }
}

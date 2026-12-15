package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando.Acao;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.homeassistant.HomeAssistantProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ControleDoArTest {

    private record Pedido(String metodo, String caminho, String autorizacao, String corpo) {
    }

    private final List<Pedido> pedidos = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private HttpServer servidor;
    private ControleDoAr controle;

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            pedidos.add(new Pedido(troca.getRequestMethod(), troca.getRequestURI().getPath(),
                    troca.getRequestHeaders().getFirst("Authorization"),
                    new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            byte[] corpo = "[]".getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, corpo.length);
            troca.getResponseBody().write(corpo);
            troca.close();
        });
        servidor.start();
        controle = new ControleDoAr(props("http://127.0.0.1:" + servidor.getAddress().getPort() + "/", "tk"));
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private static HomeAssistantProperties props(String url, String token) {
        return new HomeAssistantProperties(null, url, token);
    }

    @Test
    void ligaComOTokenDoHa() {
        controle.enviar(new Comando("climate.quarto", Acao.LIGAR, null, null));

        assertThat(pedidos).containsExactly(new Pedido("POST", "/api/services/climate/turn_on", "Bearer tk",
                "{\"entity_id\":\"climate.quarto\"}"));
    }

    @Test
    void desliga() {
        controle.enviar(new Comando("climate.quarto", Acao.DESLIGAR, null, null));

        assertThat(pedidos).extracting(Pedido::caminho).containsExactly("/api/services/climate/turn_off");
    }

    @Test
    void ajustaATemperatura() {
        controle.enviar(new Comando("climate.quarto", Acao.TEMPERATURA, 23.5, null));

        assertThat(pedidos.getFirst().caminho()).isEqualTo("/api/services/climate/set_temperature");
        assertThat(pedidos.getFirst().corpo()).isEqualTo("{\"entity_id\":\"climate.quarto\",\"temperature\":23.5}");
    }

    @Test
    void trocaOModo() {
        controle.enviar(new Comando("climate.quarto", Acao.MODO, null, "dry"));

        assertThat(pedidos.getFirst().caminho()).isEqualTo("/api/services/climate/set_hvac_mode");
        assertThat(pedidos.getFirst().corpo()).isEqualTo("{\"entity_id\":\"climate.quarto\",\"hvac_mode\":\"dry\"}");
    }

    @Test
    void recusaComandoInvalidoSemChamarOHa() {
        for (Comando c : List.of(
                new Comando("light.sala", Acao.LIGAR, null, null),
                new Comando(null, Acao.LIGAR, null, null),
                new Comando("climate.quarto", null, null, null),
                new Comando("climate.quarto", Acao.TEMPERATURA, null, null),
                new Comando("climate.quarto", Acao.TEMPERATURA, 15.5, null),
                new Comando("climate.quarto", Acao.TEMPERATURA, 30.5, null),
                new Comando("climate.quarto", Acao.MODO, null, null),
                new Comando("climate.quarto", Acao.MODO, null, "off"),
                new Comando("climate.quarto", Acao.MODO, null, "turbo"))) {
            assertThatThrownBy(() -> controle.enviar(c)).as(c.toString()).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(pedidos).isEmpty();
    }

    @Test
    void aceitaOsLimitesDaTemperatura() {
        controle.enviar(new Comando("climate.quarto", Acao.TEMPERATURA, 16.0, null));
        controle.enviar(new Comando("climate.quarto", Acao.TEMPERATURA, 30.0, null));

        assertThat(pedidos).hasSize(2);
    }

    @Test
    void haRecusandoOComandoDa400() {
        status = 400;
        assertThatThrownBy(() -> controle.enviar(new Comando("climate.quarto", Acao.MODO, null, "heat")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("não aceitou");
    }

    @Test
    void tokenRecusadoOuHaForaDoArDa503() {
        for (int recusado : new int[]{401, 403}) {
            status = recusado;
            assertThatThrownBy(() -> controle.enviar(new Comando("climate.quarto", Acao.LIGAR, null, null)))
                    .as("status %d", recusado)
                    .isInstanceOf(ServicoIndisponivelException.class).hasMessageContaining("token");
        }
        status = 500;
        assertThatThrownBy(() -> controle.enviar(new Comando("climate.quarto", Acao.LIGAR, null, null)))
                .isInstanceOf(ServicoIndisponivelException.class).hasMessageContaining("não conseguiu falar com o ar");
        servidor.stop(0);
        assertThatThrownBy(() -> controle.enviar(new Comando("climate.quarto", Acao.LIGAR, null, null)))
                .isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void semUrlOuTokenDa503SemChamarNada() {
        for (var p : List.of(props("", "tk"), props("http://ha", " "), props(null, null))) {
            assertThatThrownBy(() -> new ControleDoAr(p).enviar(new Comando("climate.quarto", Acao.LIGAR, null, null)))
                    .isInstanceOf(ServicoIndisponivelException.class).hasMessageContaining("HA_TOKEN");
        }
        assertThat(pedidos).isEmpty();
    }
}

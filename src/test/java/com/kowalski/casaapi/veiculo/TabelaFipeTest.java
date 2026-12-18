package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TabelaFipeTest {

    private record Resposta(int status, String corpo) {
    }

    private final Map<String, Resposta> respostas = new ConcurrentHashMap<>();
    private final Map<String, String> tokens = new ConcurrentHashMap<>();
    private HttpServer servidor;
    private TabelaFipe tabela;

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            String caminho = troca.getRequestURI().getPath();
            String token = troca.getRequestHeaders().getFirst("X-Subscription-Token");
            if (token != null) tokens.put(caminho, token);
            var resposta = respostas.getOrDefault(caminho, new Resposta(404, "{\"error\":\"not found\"}"));
            byte[] corpo = resposta.corpo().getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(resposta.status(), corpo.length);
            troca.getResponseBody().write(corpo);
            troca.close();
        });
        servidor.start();
        tabela = new TabelaFipe(new FipeProperties("http://127.0.0.1:" + servidor.getAddress().getPort() + "/fipe/", "tk"));
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    @Test
    void consultaPorCodigoConverteValorEMes() {
        respostas.put("/fipe/cars/005329-5/years/2011-3", new Resposta(200, """
                {"vehicleType":1,"price":"R$ 59.777,00","brand":"VW - VolksWagen","model":"AMAROK CD2.0",
                 "modelYear":2011,"fuel":"Diesel","codeFipe":"005329-5","referenceMonth":"novembro de 2026","fuelAcronym":"D"}
                """));

        var consulta = tabela.consultar("005329-5", "2011-3");

        assertThat(consulta.marca()).isEqualTo("VW - VolksWagen");
        assertThat(consulta.ano()).isEqualTo(2011);
        assertThat(consulta.anoModelo()).isEqualTo("2011-3");
        assertThat(consulta.valor()).isEqualByComparingTo("59777.00");
        assertThat(consulta.mesReferencia()).isEqualTo("11/2026");
        assertThat(tokens).containsEntry("/fipe/cars/005329-5/years/2011-3", "tk");
    }

    @Test
    void listasViramOpcoes() {
        respostas.put("/fipe/cars/brands", new Resposta(200, "[{\"code\":\"59\",\"name\":\"VW - VolksWagen\"},{\"code\":\"21\",\"name\":\"Fiat\"}]"));

        assertThat(tabela.marcas()).extracting(VeiculoDtos.OpcaoFipe::codigo).containsExactly("59", "21");
    }

    @Test
    void codigoInexistenteDa404() {
        assertThatThrownBy(() -> tabela.anosDoCodigo("999999-9")).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void limiteDeConsultasDa503() {
        respostas.put("/fipe/cars/brands", new Resposta(429, "{}"));

        assertThatThrownBy(() -> tabela.marcas()).isInstanceOf(ServicoIndisponivelException.class)
                .hasMessageContaining("Limite");
    }

    @Test
    void respostaEstranhaDa503() {
        respostas.put("/fipe/cars/005329-5/years/2011-3", new Resposta(200, """
                {"price":"cinquenta mil","brand":"VW","model":"X","modelYear":2011,"fuel":"Diesel","codeFipe":"005329-5",
                 "referenceMonth":"novembro de 2026"}
                """));

        assertThatThrownBy(() -> tabela.consultar("005329-5", "2011-3")).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void valorZeradoDa503() {
        respostas.put("/fipe/cars/005329-5/years/2011-3", new Resposta(200, """
                {"price":"R$ 0,00","brand":"VW","model":"X","modelYear":2011,"fuel":"Diesel","codeFipe":"005329-5",
                 "referenceMonth":"novembro de 2026"}
                """));

        assertThatThrownBy(() -> tabela.consultar("005329-5", "2011-3")).isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("A tabela FIPE respondeu num formato inesperado");
    }

    @Test
    void parametroForaDoFormatoNemChegaNaFipe() {
        assertThatThrownBy(() -> tabela.modelos("59/../x")).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> tabela.consultar("005329-5", "../2011")).isInstanceOf(RegraDeNegocioException.class);
    }
}

package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.comum.PiholeRecusouException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.function.Function;

@Slf4j
@Component
@EnableConfigurationProperties(PiholeProperties.class)
public class ClientePihole {

    private static final Duration ESPERA_CONEXAO = Duration.ofSeconds(3);
    private static final Duration ESPERA_RESPOSTA = Duration.ofSeconds(20);
    private static final Duration ESPERA_ATUALIZAR_LISTAS = Duration.ofMinutes(10);
    private static final Duration PAUSA_APOS_SENHA_RECUSADA = Duration.ofMinutes(1);
    private static final String CABECALHO_SESSAO = "X-FTL-SID";

    private final PiholeProperties props;
    private final Clock relogio;
    private final RestClient http;
    private final RestClient httpDemorado;
    private final Object travaDaSessao = new Object();
    private String sessao;
    private Instant senhaRecusadaEm;

    public ClientePihole(PiholeProperties props, Clock relogio) {
        this.props = props;
        this.relogio = relogio;
        this.http = cliente(props, ESPERA_RESPOSTA);
        this.httpDemorado = cliente(props, ESPERA_ATUALIZAR_LISTAS);
    }

    private static RestClient cliente(PiholeProperties props, Duration esperaResposta) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(ESPERA_CONEXAO);
        fabrica.setReadTimeout(esperaResposta);
        var construtor = RestClient.builder().requestFactory(fabrica);
        if (props.url() != null) construtor.baseUrl(props.url() + "/api");
        return construtor.build();
    }

    public JsonNode ler(String caminho, Object... variaveis) {
        return chamar(HttpMethod.GET, uri -> uri.path(caminho).build(variaveis), null);
    }

    public JsonNode ler(Function<UriBuilder, URI> uri) {
        return chamar(HttpMethod.GET, uri, null);
    }

    public JsonNode enviar(HttpMethod metodo, Function<UriBuilder, URI> uri, Object corpo) {
        return chamar(metodo, uri, corpo);
    }

    public String executarDemorado(String caminho) {
        return comSessao(sid -> comCabecalho(httpDemorado.post().uri(uri -> uri.path(caminho).build()), sid)
                .retrieve().body(String.class));
    }

    private JsonNode chamar(HttpMethod metodo, Function<UriBuilder, URI> uri, Object corpo) {
        return comSessao(sid -> {
            var pedido = comCabecalho(http.method(metodo).uri(uri), sid);
            if (corpo != null) pedido.contentType(MediaType.APPLICATION_JSON).body(corpo);
            return pedido.retrieve().body(JsonNode.class);
        });
    }

    private static RestClient.RequestBodySpec comCabecalho(RestClient.RequestBodySpec pedido, String sid) {
        return sid.isEmpty() ? pedido : pedido.header(CABECALHO_SESSAO, sid);
    }

    private <T> T comSessao(Function<String, T> chamada) {
        if (!props.configurado()) {
            throw new ServicoIndisponivelException("Pi-hole não configurado: defina PIHOLE_URL e PIHOLE_SENHA na casa-api", null);
        }
        String sid = sessaoAtual();
        try {
            return chamada.apply(sid);
        } catch (HttpClientErrorException.Unauthorized _) {
            descartar(sid);
        } catch (RestClientException e) {
            throw traduzir(e);
        }
        try {
            return chamada.apply(sessaoAtual());
        } catch (RestClientException e) {
            throw traduzir(e);
        }
    }

    private String sessaoAtual() {
        synchronized (travaDaSessao) {
            if (sessao != null) return sessao;
            if (senhaRecusadaEm != null && relogio.instant().isBefore(senhaRecusadaEm.plus(PAUSA_APOS_SENHA_RECUSADA))) {
                throw senhaRecusada();
            }
            sessao = entrar();
            return sessao;
        }
    }

    private void descartar(String sid) {
        synchronized (travaDaSessao) {
            if (sid.equals(sessao)) sessao = null;
        }
    }

    private String entrar() {
        try {
            JsonNode resposta = http.post().uri("/auth").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("password", props.senha())).retrieve().body(JsonNode.class);
            JsonNode s = resposta == null ? null : resposta.path("session");
            if (s == null || !s.path("valid").asBoolean(false)) {
                senhaRecusadaEm = relogio.instant();
                throw senhaRecusada();
            }
            senhaRecusadaEm = null;
            return s.path("sid").isString() ? s.path("sid").stringValue() : "";
        } catch (HttpClientErrorException.Unauthorized _) {
            senhaRecusadaEm = relogio.instant();
            throw senhaRecusada();
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw new ServicoIndisponivelException("O Pi-hole está recusando novos logins agora; tente de novo em alguns minutos", e);
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("Pi-hole indisponível no momento", e);
        }
    }

    private static ServicoIndisponivelException senhaRecusada() {
        return new ServicoIndisponivelException("O Pi-hole recusou a senha: confira PIHOLE_SENHA na casa-api", null);
    }

    private RuntimeException traduzir(RestClientException e) {
        return switch (e) {
            case HttpClientErrorException.Unauthorized _ -> senhaRecusada();
            case HttpClientErrorException.NotFound _ -> new RecursoNaoEncontradoException("Não encontrado no Pi-hole");
            case HttpClientErrorException.BadRequest erro ->
                    new RegraDeNegocioException("O Pi-hole recusou o pedido: " + mensagemDoPihole(erro));
            case HttpClientErrorException.Forbidden erro ->
                    new PiholeRecusouException("O Pi-hole não permitiu essa ação: " + mensagemDoPihole(erro));
            case HttpClientErrorException.Conflict erro ->
                    new PiholeRecusouException("O Pi-hole recusou: " + mensagemDoPihole(erro));
            default -> new ServicoIndisponivelException("Pi-hole indisponível no momento", e);
        };
    }

    private static String mensagemDoPihole(HttpStatusCodeException erro) {
        try {
            JsonNode corpo = erro.getResponseBodyAs(JsonNode.class);
            JsonNode detalhe = corpo == null ? null : corpo.path("error");
            if (detalhe != null && detalhe.path("message").isString()) {
                String hint = detalhe.path("hint").isString() ? " (" + detalhe.path("hint").stringValue() + ")" : "";
                return detalhe.path("message").stringValue() + hint;
            }
        } catch (RuntimeException _) {
            return erro.getStatusText();
        }
        return erro.getStatusText();
    }

    @PreDestroy
    void sair() {
        String sid;
        synchronized (travaDaSessao) {
            sid = sessao;
            sessao = null;
        }
        if (sid == null || sid.isEmpty()) return;
        try {
            http.delete().uri("/auth").header(CABECALHO_SESSAO, sid).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.debug("Não foi possível encerrar a sessão no Pi-hole: {}", e.getMessage());
        }
    }
}

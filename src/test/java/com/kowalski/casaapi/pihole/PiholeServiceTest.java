package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.comum.PiholeRecusouException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.pihole.PiholeDtos.AlteracaoDominio;
import com.kowalski.casaapi.pihole.PiholeDtos.FiltroConsultas;
import com.kowalski.casaapi.pihole.PiholeDtos.NovoDominio;
import com.kowalski.casaapi.pihole.PiholeDtos.PedidoBloqueio;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PiholeServiceTest {

    private record Resposta(int status, String corpo) {
    }

    private record Pedido(String metodo, String caminhoCru, String consultaCrua, String sid, String corpo) {
    }

    private static final String SENHA = "senha-app";

    private final Map<String, Resposta> respostas = new ConcurrentHashMap<>();
    private final List<Pedido> pedidos = new CopyOnWriteArrayList<>();
    private final AtomicInteger logins = new AtomicInteger();
    private volatile String sidValido = "sid-1";
    private HttpServer servidor;

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::atender);
        servidor.start();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private void atender(HttpExchange troca) throws IOException {
        String metodo = troca.getRequestMethod();
        String caminho = troca.getRequestURI().getRawPath();
        String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String sid = troca.getRequestHeaders().getFirst("X-FTL-SID");
        Resposta resposta;
        if (caminho.equals("/api/auth") && metodo.equals("POST")) {
            logins.incrementAndGet();
            resposta = corpo.contains("\"" + SENHA + "\"")
                    ? new Resposta(200, "{\"session\":{\"valid\":true,\"sid\":\"" + sidValido + "\",\"validity\":1800}}")
                    : new Resposta(401, "{\"session\":{\"valid\":false,\"sid\":null}}");
        } else {
            pedidos.add(new Pedido(metodo, caminho, troca.getRequestURI().getRawQuery(), sid, corpo));
            resposta = !sidValido.equals(sid)
                    ? new Resposta(401, "{\"error\":{\"key\":\"unauthorized\",\"message\":\"Unauthorized\"}}")
                    : respostas.getOrDefault(metodo + " " + caminho, new Resposta(404, "{\"error\":{\"message\":\"Not found\"}}"));
        }
        byte[] bytes = resposta.corpo().getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().add("Content-Type", "application/json");
        troca.sendResponseHeaders(resposta.status(), resposta.status() == 204 ? -1 : bytes.length);
        if (resposta.status() != 204) troca.getResponseBody().write(bytes);
        troca.close();
    }

    private static JsonNode json(String texto) {
        return JsonMapper.shared().readTree(texto);
    }

    private JsonNode corpoEnviado() {
        return json(pedidos.getLast().corpo());
    }

    private PiholeService servico(String senha) {
        var props = new PiholeProperties("http://127.0.0.1:" + servidor.getAddress().getPort() + "/", senha);
        return new PiholeService(new ClientePihole(props, Clock.systemUTC()));
    }

    private void responder(String metodoECaminho, String json) {
        respostas.put(metodoECaminho, new Resposta(200, json));
    }

    @Test
    void resumoEntraUmaVezEConverteOsNumeros() {
        responder("GET /api/stats/summary", """
                {"queries":{"total":1000,"blocked":250,"percent_blocked":25.04,"unique_domains":300,"forwarded":500,
                 "cached":250,"frequency":0.66,"types":{"A":600,"AAAA":400,"MX":0},"status":{"GRAVITY":250,"CACHE":250}},
                 "clients":{"active":8,"total":12},"gravity":{"domains_being_blocked":150000,"last_update":1764932400}}
                """);
        responder("GET /api/dns/blocking", "{\"blocking\":\"enabled\",\"timer\":null}");
        responder("GET /api/stats/upstreams", """
                {"upstreams":[{"ip":"1.1.1.1","name":"one.one.one.one","port":53,"count":480,
                  "statistics":{"response":0.01234,"variance":0.001}},
                  {"ip":"blocklist","name":"blocklist","port":-1,"count":250,"statistics":{"response":0,"variance":0}}]}
                """);
        responder("GET /api/history", "{\"history\":[{\"timestamp\":1764932400,\"total\":40,\"cached\":10,\"blocked\":5,\"forwarded\":25}]}");

        var resumo = servico(SENHA).resumo();

        assertThat(logins.get()).isEqualTo(1);
        assertThat(pedidos).allMatch(p -> "sid-1".equals(p.sid()));
        assertThat(resumo.bloqueio().estado()).isEqualTo(EstadoBloqueio.LIGADO);
        assertThat(resumo.bloqueio().segundosRestantes()).isNull();
        assertThat(resumo.consultas().pctBloqueadas()).isEqualTo(25.0);
        assertThat(resumo.consultas().porSegundo()).isEqualTo(0.7);
        assertThat(resumo.clientes().ativos()).isEqualTo(8);
        assertThat(resumo.listaDeBloqueio().dominios()).isEqualTo(150000);
        assertThat(resumo.listaDeBloqueio().atualizadaEm()).isEqualTo(LocalDateTime.of(2025, 12, 5, 8, 0));
        assertThat(resumo.tipos()).containsExactly(Map.entry("A", 600L), Map.entry("AAAA", 400L));
        assertThat(resumo.servidoresDns().getFirst().tempoMs()).isEqualTo(12.3);
        assertThat(resumo.servidoresDns().get(1).porta()).isNull();
        assertThat(resumo.historico()).singleElement().satisfies(p -> {
            assertThat(p.total()).isEqualTo(40);
            assertThat(p.bloqueadas()).isEqualTo(5);
        });
    }

    @Test
    void sessaoExpiradaEntraDeNovoERepete() {
        responder("GET /api/domains", "{\"domains\":[]}");
        var servico = servico(SENHA);
        servico.dominios();

        sidValido = "sid-2";
        responder("DELETE /api/info/messages/5", "{}");
        servico.apagarMensagem(5);

        assertThat(logins.get()).isEqualTo(2);
        assertThat(pedidos.getLast().sid()).isEqualTo("sid-2");
    }

    @Test
    void senhaRecusadaDa503ENaoTentaDeNovoLogoEmSeguida() {
        var servico = servico("errada");

        assertThatThrownBy(servico::listas).isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("O Pi-hole recusou a senha: confira PIHOLE_SENHA na casa-api");
        assertThatThrownBy(servico::listas).isInstanceOf(ServicoIndisponivelException.class);
        assertThat(logins.get()).isEqualTo(1);
    }

    @Test
    void semConfiguracaoDa503SemChamarOPihole() {
        assertThatThrownBy(() -> servico(null).resumo()).isInstanceOf(ServicoIndisponivelException.class)
                .hasMessageContaining("PIHOLE_SENHA");
        assertThat(logins.get()).isZero();
    }

    @Test
    void piholeForaDoArDa503() {
        var servico = servico(SENHA);
        servidor.stop(0);

        assertThatThrownBy(servico::dominios).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void consultasMandaOsFiltrosCodificados() {
        responder("GET /api/queries", """
                {"queries":[{"id":9,"time":1764932400.5,"type":"A","domain":"ads.exemplo.com","cname":null,
                  "status":"GRAVITY","client":{"ip":"192.168.1.20","name":"celular"},"reply":{"type":"IP","time":0.0021},
                  "upstream":null}],"cursor":120,"recordsTotal":5000,"recordsFiltered":1}
                """);

        var pagina = servico(SENHA).consultas(new FiltroConsultas("a&b.com", null, "A", "GRAVITY", 0, null, 9999));

        assertThat(pedidos.getLast().consultaCrua()).contains("length=500").contains("domain=a%26b.com")
                .contains("type=A").contains("status=GRAVITY").doesNotContain("client_ip").doesNotContain("cursor");
        assertThat(pagina.cursor()).isEqualTo(120);
        assertThat(pagina.consultas()).singleElement().satisfies(c -> {
            assertThat(c.bloqueada()).isTrue();
            assertThat(c.clienteNome()).isEqualTo("celular");
            assertThat(c.respostaMs()).isEqualTo(2.1);
        });
    }

    @Test
    void pausarMandaOTempoELigarNao() {
        responder("POST /api/dns/blocking", "{\"blocking\":\"disabled\",\"timer\":300.0}");
        var servico = servico(SENHA);

        var bloqueio = servico.alterarBloqueio(new PedidoBloqueio(false, 300));
        assertThat(bloqueio.estado()).isEqualTo(EstadoBloqueio.DESLIGADO);
        assertThat(bloqueio.segundosRestantes()).isEqualTo(300);
        assertThat(corpoEnviado()).isEqualTo(json("{\"blocking\":false,\"timer\":300}"));

        servico.alterarBloqueio(new PedidoBloqueio(true, 300));
        assertThat(corpoEnviado()).isEqualTo(json("{\"blocking\":true,\"timer\":null}"));
    }

    @Test
    void novoDominioRepetidoDa400ComMensagemClara() {
        responder("POST /api/domains/deny/exact", """
                {"domains":[],"processed":{"success":[],"errors":[{"item":"x.com","error":"UNIQUE constraint failed: domainlist.domain, domainlist.type"}]}}
                """);

        assertThatThrownBy(() -> servico(SENHA).adicionarDominio(new NovoDominio(" x.com ", TipoDominio.BLOQUEADO, FormaDominio.EXATO, "")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Esse item já está cadastrado no Pi-hole");
        assertThat(corpoEnviado()).isEqualTo(json("{\"domain\":\"x.com\",\"comment\":null,\"enabled\":true}"));
    }

    @Test
    void alterarERemoverDominioUsamOTipoEADominioCodificadoNoCaminho() {
        responder("GET /api/domains", """
                {"domains":[{"id":7,"domain":"(^|\\\\.)ads/x$","unicode":"(^|\\\\.)ads/x$","type":"deny","kind":"regex",
                  "comment":"antigo","groups":[0,2],"enabled":true,"date_added":1764932400,"date_modified":1764932400}]}
                """);
        String caminho = "/api/domains/deny/regex/%28%5E%7C%5C.%29ads%2Fx%24";
        responder("PUT " + caminho, """
                {"domains":[{"id":7,"domain":"(^|\\\\.)ads/x$","type":"deny","kind":"regex","comment":"novo","groups":[0,2],
                  "enabled":false}],"processed":{"success":[{"item":"x"}],"errors":[]}}
                """);
        respostas.put("DELETE " + caminho, new Resposta(204, ""));
        var servico = servico(SENHA);

        var dominio = servico.alterarDominio(7, new AlteracaoDominio(false, "novo"));
        assertThat(dominio.ativo()).isFalse();
        assertThat(dominio.forma()).isEqualTo(FormaDominio.REGEX);
        assertThat(corpoEnviado()).isEqualTo(json("""
                {"type":"deny","kind":"regex","comment":"novo","groups":[0,2],"enabled":false}"""));

        servico.removerDominio(7);
        assertThat(pedidos.getLast().metodo()).isEqualTo("DELETE");
        assertThat(pedidos.getLast().caminhoCru()).isEqualTo(caminho);
    }

    @Test
    void ativarSemComentarioMantemOAtualEComentarioVazioApaga() {
        responder("GET /api/lists", """
                {"lists":[{"id":1,"address":"https://exemplo.com/lista.txt","type":"block","comment":"da casa","groups":[0],
                  "enabled":true}]}
                """);
        responder("PUT /api/lists/https%3A%2F%2Fexemplo.com%2Flista.txt", """
                {"lists":[{"id":1,"address":"https://exemplo.com/lista.txt","type":"block","comment":"da casa","enabled":false}],
                 "processed":{"success":[{"item":"x"}],"errors":[]}}
                """);
        var servico = servico(SENHA);

        servico.alterarLista(1, new PiholeDtos.AlteracaoLista(false, null));
        assertThat(corpoEnviado()).isEqualTo(json("""
                {"type":"block","comment":"da casa","groups":[0],"enabled":false}"""));

        servico.alterarLista(1, new PiholeDtos.AlteracaoLista(true, " "));
        assertThat(corpoEnviado()).isEqualTo(json("""
                {"type":"block","comment":null,"groups":[0],"enabled":true}"""));
    }

    @Test
    void novaListaMandaOEnderecoSemEspacosEOComentario() {
        responder("POST /api/lists", """
                {"lists":[{"id":2,"address":"https://exemplo.com/nova.txt","type":"allow","comment":"teste","groups":[0],
                  "enabled":true}],"processed":{"success":[{"item":"x"}],"errors":[]}}
                """);

        servico(SENHA).adicionarLista(new PiholeDtos.NovaLista(" https://exemplo.com/nova.txt ", TipoLista.PERMISSAO, " teste "));

        assertThat(pedidos.getLast().consultaCrua()).isEqualTo("type=allow");
        assertThat(corpoEnviado()).isEqualTo(json("""
                {"address":"https://exemplo.com/nova.txt","comment":"teste","enabled":true}"""));
    }

    @Test
    void dominioInexistenteDa404() {
        responder("GET /api/domains", "{\"domains\":[]}");

        assertThatThrownBy(() -> servico(SENHA).removerDominio(99)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void listasConvertemASituacaoERemoverUsaOEnderecoEOTipo() {
        responder("GET /api/lists", """
                {"lists":[{"id":1,"address":"https://exemplo.com/lista.txt","type":"block","comment":null,"groups":[0],
                  "enabled":true,"number":120000,"invalid_domains":3,"status":2,"date_added":1764932400,"date_updated":1764932400}]}
                """);
        respostas.put("DELETE /api/lists/https%3A%2F%2Fexemplo.com%2Flista.txt", new Resposta(204, ""));
        var servico = servico(SENHA);

        assertThat(servico.listas()).singleElement().satisfies(l -> {
            assertThat(l.tipo()).isEqualTo(TipoLista.BLOQUEIO);
            assertThat(l.situacao()).isEqualTo(SituacaoLista.SEM_MUDANCA);
            assertThat(l.dominios()).isEqualTo(120000);
        });

        servico.removerLista(1);
        assertThat(pedidos.getLast().consultaCrua()).isEqualTo("type=block");
    }

    @Test
    void atualizarListasDevolveAsUltimasLinhasSemCores() {
        responder("POST /api/action/gravity", "  [i] Baixando\r  [\u001B[1;32m✓\u001B[0m] Baixando\n\n  [✓] Pronto\n");

        var resultado = servico(SENHA).atualizarListas();

        assertThat(resultado.saida()).containsExactly("[✓] Baixando", "[✓] Pronto");
    }

    @Test
    void atualizacaoJaRodandoDa409() {
        respostas.put("POST /api/action/gravity", new Resposta(409, "{\"error\":{\"key\":\"conflict\",\"message\":\"Gravity is already running\"}}"));

        assertThatThrownBy(() -> servico(SENHA).atualizarListas()).isInstanceOf(PiholeRecusouException.class)
                .hasMessage("O Pi-hole recusou: Gravity is already running");
    }

    @Test
    void sistemaMostraAtualizacaoDisponivel() {
        responder("GET /api/info/version", """
                {"version":{"core":{"local":{"version":"v6.6"},"remote":{"version":"v6.7"}},
                 "web":{"local":{"version":"v6.6.1"},"remote":{"version":"v6.6.1"}},"ftl":{"local":{"version":"v6.9"},"remote":{"version":null}}}}
                """);
        responder("GET /api/info/system", """
                {"system":{"uptime":3600,"memory":{"ram":{"%used":41.27}},"cpu":{"%cpu":3.45,"load":{"raw":[0.5,0.25,0.125]}},
                 "ftl":{"%mem":1.2,"%cpu":0.3}}}
                """);
        responder("GET /api/info/sensors", "{\"sensors\":{\"cpu_temp\":48.04}}");
        responder("GET /api/info/messages", "{\"messages\":[{\"id\":3,\"timestamp\":1764932400,\"type\":\"LOAD\",\"plain\":\"Carga alta\"}]}");
        responder("GET /api/info/database", "{\"size\":3690496,\"queries\":100,\"queries_disk\":5000,\"earliest_timestamp_disk\":1764932400}");
        responder("GET /api/info/ftl", "{\"ftl\":{\"privacy_level\":0}}");

        var sistema = servico(SENHA).sistema();

        assertThat(sistema.versoes()).extracting(PiholeDtos.Versao::temAtualizacao).containsExactly(true, false, false);
        assertThat(sistema.uso().carga()).containsExactly(0.5, 0.3, 0.1);
        assertThat(sistema.uso().temperatura()).isEqualTo(48.0);
        assertThat(sistema.mensagens()).singleElement().extracting(PiholeDtos.Mensagem::texto).isEqualTo("Carga alta");
        assertThat(sistema.banco().consultas()).isEqualTo(5000);
        assertThat(sistema.nivelDePrivacidade()).isZero();
    }
}

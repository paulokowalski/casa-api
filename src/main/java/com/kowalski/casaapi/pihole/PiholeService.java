package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.pihole.PiholeDtos.AlteracaoDominio;
import com.kowalski.casaapi.pihole.PiholeDtos.AlteracaoLista;
import com.kowalski.casaapi.pihole.PiholeDtos.Aparelho;
import com.kowalski.casaapi.pihole.PiholeDtos.Bloqueio;
import com.kowalski.casaapi.pihole.PiholeDtos.Dominio;
import com.kowalski.casaapi.pihole.PiholeDtos.FiltroConsultas;
import com.kowalski.casaapi.pihole.PiholeDtos.Lista;
import com.kowalski.casaapi.pihole.PiholeDtos.NovaLista;
import com.kowalski.casaapi.pihole.PiholeDtos.NovoDominio;
import com.kowalski.casaapi.pihole.PiholeDtos.PaginaConsultas;
import com.kowalski.casaapi.pihole.PiholeDtos.PedidoBloqueio;
import com.kowalski.casaapi.pihole.PiholeDtos.Ranking;
import com.kowalski.casaapi.pihole.PiholeDtos.ResultadoAcao;
import com.kowalski.casaapi.pihole.PiholeDtos.Resumo;
import com.kowalski.casaapi.pihole.PiholeDtos.Sistema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import static com.kowalski.casaapi.pihole.ConversaoDaGerencia.comentario;
import static com.kowalski.casaapi.pihole.ConversaoDaGerencia.comentarioNovoOuAtual;
import static com.kowalski.casaapi.pihole.ConversaoDaGerencia.porId;
import static com.kowalski.casaapi.pihole.ConversaoDaGerencia.primeiro;
import static com.kowalski.casaapi.pihole.LeiturasEmParalelo.esperar;
import static com.kowalski.casaapi.pihole.LeiturasEmParalelo.iniciar;

@Service
@RequiredArgsConstructor
public class PiholeService {

    static final int MAXIMO_RANKING = 50;
    static final int MAXIMO_CONSULTAS = 500;
    private static final int MAXIMO_APARELHOS = 200;
    private static final int MAXIMO_ENDERECOS_POR_APARELHO = 10;

    private final ClientePihole pihole;

    public Resumo resumo() {
        try (var paralelo = Executors.newVirtualThreadPerTaskExecutor()) {
            var resumo = iniciar(paralelo, () -> pihole.ler("/stats/summary"));
            var bloqueio = iniciar(paralelo, () -> pihole.ler("/dns/blocking"));
            var upstreams = iniciar(paralelo, () -> pihole.ler("/stats/upstreams"));
            var historico = iniciar(paralelo, () -> pihole.ler("/history"));
            return ConversaoPihole.resumo(esperar(resumo), esperar(bloqueio), esperar(upstreams), esperar(historico));
        }
    }

    public Ranking ranking(int quantidade) {
        int n = Math.clamp(quantidade, 1, MAXIMO_RANKING);
        try (var paralelo = Executors.newVirtualThreadPerTaskExecutor()) {
            var dominios = iniciar(paralelo, () -> pihole.ler(u -> u.path("/stats/top_domains").queryParam("count", n).build()));
            var bloqueados = iniciar(paralelo, () -> pihole.ler(u -> u.path("/stats/top_domains")
                    .queryParam("blocked", true).queryParam("count", n).build()));
            var clientes = iniciar(paralelo, () -> pihole.ler(u -> u.path("/stats/top_clients").queryParam("count", n).build()));
            return new Ranking(ConversaoPihole.dominios(esperar(dominios)), ConversaoPihole.dominios(esperar(bloqueados)),
                    ConversaoPihole.clientes(esperar(clientes)));
        }
    }

    public PaginaConsultas consultas(FiltroConsultas filtro) {
        return ConversaoPihole.consultas(pihole.ler(u -> {
            Map<String, Object> valores = new HashMap<>();
            u.path("/queries").queryParam("length", Math.clamp(filtro.quantidade(), 1, MAXIMO_CONSULTAS))
                    .queryParam("start", Math.max(0, filtro.inicio()));
            if (filtro.cursor() != null) u.queryParam("cursor", filtro.cursor());
            seInformado(u, valores, "domain", filtro.dominio());
            seInformado(u, valores, "client_ip", filtro.cliente());
            seInformado(u, valores, "type", filtro.tipo());
            seInformado(u, valores, "status", filtro.situacao());
            return u.build(valores);
        }));
    }

    private static void seInformado(UriBuilder u, Map<String, Object> valores, String nome, String valor) {
        if (valor == null || valor.isBlank()) return;
        u.queryParam(nome, "{" + nome + "}");
        valores.put(nome, valor.strip());
    }

    public List<Aparelho> aparelhos() {
        return ConversaoPihole.aparelhos(pihole.ler(u -> u.path("/network/devices")
                .queryParam("max_devices", MAXIMO_APARELHOS)
                .queryParam("max_addresses", MAXIMO_ENDERECOS_POR_APARELHO).build()));
    }

    public Sistema sistema() {
        try (var paralelo = Executors.newVirtualThreadPerTaskExecutor()) {
            var versao = iniciar(paralelo, () -> pihole.ler("/info/version"));
            var sistema = iniciar(paralelo, () -> pihole.ler("/info/system"));
            var sensores = iniciar(paralelo, () -> pihole.ler("/info/sensors"));
            var mensagens = iniciar(paralelo, () -> pihole.ler("/info/messages"));
            var banco = iniciar(paralelo, () -> pihole.ler("/info/database"));
            var ftl = iniciar(paralelo, () -> pihole.ler("/info/ftl"));
            return new Sistema(ConversaoPihole.versoes(esperar(versao)), ConversaoPihole.uso(esperar(sistema), esperar(sensores)),
                    ConversaoPihole.mensagens(esperar(mensagens)), ConversaoPihole.banco(esperar(banco)),
                    ConversaoPihole.nivelDePrivacidade(esperar(ftl)));
        }
    }

    public Bloqueio alterarBloqueio(PedidoBloqueio pedido) {
        var corpo = new CorposDoPihole.Bloqueio(pedido.ligado(), pedido.ligado() ? null : pedido.segundos());
        return ConversaoPihole.bloqueio(pihole.enviar(HttpMethod.POST, u -> u.path("/dns/blocking").build(), corpo));
    }

    public ResultadoAcao atualizarListas() {
        String saida = pihole.executarDemorado("/action/gravity");
        return new ResultadoAcao("Listas de bloqueio atualizadas", ConversaoDaGerencia.ultimasLinhas(saida));
    }

    public ResultadoAcao reiniciarDns() {
        pihole.enviar(HttpMethod.POST, u -> u.path("/action/restartdns").build(), null);
        return new ResultadoAcao("DNS do Pi-hole reiniciado", List.of());
    }

    public void apagarMensagem(long id) {
        pihole.enviar(HttpMethod.DELETE, u -> u.path("/info/messages/{id}").build(id), null);
    }

    public List<Dominio> dominios() {
        return ConversaoDaGerencia.dominiosDaLista(pihole.ler("/domains"));
    }

    public Dominio adicionarDominio(NovoDominio novo) {
        var corpo = new CorposDoPihole.DominioNovo(novo.dominio().strip(), comentario(novo.comentario()), true);
        JsonNode resposta = pihole.enviar(HttpMethod.POST,
                u -> u.path("/domains/{tipo}/{forma}").build(novo.tipo().noPihole, novo.forma().noPihole), corpo);
        return primeiro(resposta, "domains", ConversaoDaGerencia::dominio);
    }

    public Dominio alterarDominio(long id, AlteracaoDominio alteracao) {
        JsonNode atual = dominioDoPihole(id);
        String tipo = atual.path("type").stringValue();
        String forma = atual.path("kind").stringValue();
        var corpo = new CorposDoPihole.DominioAlterado(tipo, forma, comentarioNovoOuAtual(alteracao.comentario(), atual),
                atual.path("groups"), alteracao.ativo());
        JsonNode resposta = pihole.enviar(HttpMethod.PUT, u -> u.path("/domains/{tipo}/{forma}/{dominio}")
                .build(tipo, forma, atual.path("domain").stringValue()), corpo);
        return primeiro(resposta, "domains", ConversaoDaGerencia::dominio);
    }

    public void removerDominio(long id) {
        JsonNode atual = dominioDoPihole(id);
        pihole.enviar(HttpMethod.DELETE, u -> u.path("/domains/{tipo}/{forma}/{dominio}").build(
                atual.path("type").stringValue(), atual.path("kind").stringValue(), atual.path("domain").stringValue()), null);
    }

    public List<Lista> listas() {
        return ConversaoDaGerencia.listas(pihole.ler("/lists"));
    }

    public Lista adicionarLista(NovaLista nova) {
        var corpo = new CorposDoPihole.ListaNova(nova.endereco().strip(), comentario(nova.comentario()), true);
        JsonNode resposta = pihole.enviar(HttpMethod.POST,
                u -> u.path("/lists").queryParam("type", nova.tipo().noPihole).build(), corpo);
        return primeiro(resposta, "lists", ConversaoDaGerencia::lista);
    }

    public Lista alterarLista(long id, AlteracaoLista alteracao) {
        JsonNode atual = listaDoPihole(id);
        String tipo = atual.path("type").stringValue();
        var corpo = new CorposDoPihole.ListaAlterada(tipo, comentarioNovoOuAtual(alteracao.comentario(), atual),
                atual.path("groups"), alteracao.ativa());
        JsonNode resposta = pihole.enviar(HttpMethod.PUT, u -> u.path("/lists/{endereco}").queryParam("type", tipo)
                .build(atual.path("address").stringValue()), corpo);
        return primeiro(resposta, "lists", ConversaoDaGerencia::lista);
    }

    public void removerLista(long id) {
        JsonNode atual = listaDoPihole(id);
        pihole.enviar(HttpMethod.DELETE, u -> u.path("/lists/{endereco}").queryParam("type", atual.path("type").stringValue())
                .build(atual.path("address").stringValue()), null);
    }

    private JsonNode dominioDoPihole(long id) {
        return porId(pihole.ler("/domains").path("domains"), id, "Domínio não encontrado no Pi-hole");
    }

    private JsonNode listaDoPihole(long id) {
        return porId(pihole.ler("/lists").path("lists"), id, "Lista não encontrada no Pi-hole");
    }
}

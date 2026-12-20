package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.pihole.PiholeDtos.Dominio;
import com.kowalski.casaapi.pihole.PiholeDtos.Lista;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

import static com.kowalski.casaapi.pihole.LeituraDoJson.hora;
import static com.kowalski.casaapi.pihole.LeituraDoJson.inteiro;
import static com.kowalski.casaapi.pihole.LeituraDoJson.texto;

final class ConversaoDaGerencia {

    private static final int LINHAS_DA_SAIDA = 15;
    private static final Pattern QUEBRA_DE_LINHA = Pattern.compile("\\r?\\n");
    private static final Pattern CODIGO_DE_COR = Pattern.compile("\\u001B\\[[;\\d]*[A-Za-z]");

    private ConversaoDaGerencia() {
    }

    static List<Dominio> dominiosDaLista(JsonNode n) {
        return n.path("domains").values().stream().map(ConversaoDaGerencia::dominio).toList();
    }

    static Dominio dominio(JsonNode d) {
        String unicode = texto(d.path("unicode"));
        return new Dominio(inteiro(d.path("id")), unicode != null ? unicode : texto(d.path("domain")),
                TipoDominio.doPihole(texto(d.path("type"))), FormaDominio.doPihole(texto(d.path("kind"))),
                texto(d.path("comment")), d.path("enabled").asBoolean(true), grupos(d), hora(d.path("date_added")).orElse(null),
                hora(d.path("date_modified")).orElse(null));
    }

    static List<Lista> listas(JsonNode n) {
        return n.path("lists").values().stream().map(ConversaoDaGerencia::lista).toList();
    }

    static Lista lista(JsonNode l) {
        return new Lista(inteiro(l.path("id")), texto(l.path("address")), TipoLista.doPihole(texto(l.path("type"))),
                texto(l.path("comment")), l.path("enabled").asBoolean(true), grupos(l), inteiro(l.path("number")),
                inteiro(l.path("invalid_domains")), SituacaoLista.doPihole(inteiro(l.path("status"))),
                hora(l.path("date_added")).orElse(null), hora(l.path("date_updated")).orElse(null));
    }

    static Optional<String> erroAoGravar(JsonNode n) {
        JsonNode erros = n.path("processed").path("errors");
        if (erros.isEmpty()) return Optional.empty();
        String erro = texto(erros.values().iterator().next().path("error"));
        if (erro != null && erro.contains("UNIQUE")) return Optional.of("Esse item já está cadastrado no Pi-hole");
        return Optional.of("O Pi-hole recusou: " + (erro == null ? "erro desconhecido" : erro));
    }

    static List<String> ultimasLinhas(String saida) {
        if (saida == null || saida.isBlank()) return List.of();
        List<String> linhas = QUEBRA_DE_LINHA.splitAsStream(CODIGO_DE_COR.matcher(saida).replaceAll(""))
                .map(l -> l.contains("\r") ? l.substring(l.lastIndexOf('\r') + 1) : l)
                .map(String::strip).filter(l -> !l.isEmpty()).toList();
        return linhas.subList(Math.max(0, linhas.size() - LINHAS_DA_SAIDA), linhas.size());
    }

    private static List<Integer> grupos(JsonNode n) {
        return n.path("groups").values().stream().filter(JsonNode::isNumber).map(JsonNode::asInt).toList();
    }

    static JsonNode porId(JsonNode itens, long id, String mensagem) {
        return itens.values().stream().filter(i -> i.path("id").isNumber() && i.path("id").asLong() == id).findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(mensagem));
    }

    static <T> T primeiro(JsonNode resposta, String campo, Function<JsonNode, T> converter) {
        ConversaoDaGerencia.erroAoGravar(resposta).ifPresent(erro -> {
            throw new RegraDeNegocioException(erro);
        });
        JsonNode itens = resposta.path(campo);
        if (itens.isEmpty()) throw new ServicoIndisponivelException("O Pi-hole gravou, mas não devolveu o item", null);
        return converter.apply(itens.values().iterator().next());
    }

    static String comentarioNovoOuAtual(String novo, JsonNode atual) {
        if (novo != null) return comentario(novo);
        return atual.path("comment").isString() ? atual.path("comment").stringValue() : null;
    }

    static String comentario(String comentario) {
        return comentario == null || comentario.isBlank() ? null : comentario.strip();
    }
}

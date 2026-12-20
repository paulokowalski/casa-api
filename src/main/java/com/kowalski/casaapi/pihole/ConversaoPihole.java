package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.pihole.PiholeDtos.Aparelho;
import com.kowalski.casaapi.pihole.PiholeDtos.BancoDeConsultas;
import com.kowalski.casaapi.pihole.PiholeDtos.Bloqueio;
import com.kowalski.casaapi.pihole.PiholeDtos.Clientes;
import com.kowalski.casaapi.pihole.PiholeDtos.Consulta;
import com.kowalski.casaapi.pihole.PiholeDtos.Consultas;
import com.kowalski.casaapi.pihole.PiholeDtos.EnderecoAparelho;
import com.kowalski.casaapi.pihole.PiholeDtos.ItemRanking;
import com.kowalski.casaapi.pihole.PiholeDtos.ListaDeBloqueio;
import com.kowalski.casaapi.pihole.PiholeDtos.Mensagem;
import com.kowalski.casaapi.pihole.PiholeDtos.PaginaConsultas;
import com.kowalski.casaapi.pihole.PiholeDtos.PontoHistorico;
import com.kowalski.casaapi.pihole.PiholeDtos.Resumo;
import com.kowalski.casaapi.pihole.PiholeDtos.ServidorDns;
import com.kowalski.casaapi.pihole.PiholeDtos.Uso;
import com.kowalski.casaapi.pihole.PiholeDtos.Versao;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.kowalski.casaapi.pihole.LeituraDoJson.MILISSEGUNDOS;
import static com.kowalski.casaapi.pihole.LeituraDoJson.decimal;
import static com.kowalski.casaapi.pihole.LeituraDoJson.hora;
import static com.kowalski.casaapi.pihole.LeituraDoJson.inteiro;
import static com.kowalski.casaapi.pihole.LeituraDoJson.texto;

final class ConversaoPihole {

    private static final Set<String> SITUACOES_BLOQUEADAS = Set.of("GRAVITY", "REGEX", "DENYLIST",
            "EXTERNAL_BLOCKED_IP", "EXTERNAL_BLOCKED_NULL", "EXTERNAL_BLOCKED_NXRA", "EXTERNAL_BLOCKED_EDE15",
            "GRAVITY_CNAME", "REGEX_CNAME", "DENYLIST_CNAME", "SPECIAL_DOMAIN");
    private static final List<String> COMPONENTES = List.of("core", "web", "ftl");

    private ConversaoPihole() {
    }

    static Bloqueio bloqueio(JsonNode n) {
        EstadoBloqueio estado = switch (texto(n.path("blocking"))) {
            case "enabled" -> EstadoBloqueio.LIGADO;
            case "disabled" -> EstadoBloqueio.DESLIGADO;
            case "failed" -> EstadoBloqueio.FALHOU;
            case null, default -> EstadoBloqueio.DESCONHECIDO;
        };
        Double timer = decimal(n.path("timer"));
        return new Bloqueio(estado, timer == null || timer <= 0 ? null : Math.round(timer));
    }

    static Resumo resumo(JsonNode resumo, JsonNode bloqueio, JsonNode upstreams, JsonNode historico) {
        JsonNode q = resumo.path("queries");
        var consultas = new Consultas(inteiro(q.path("total")), inteiro(q.path("blocked")),
                arredondar(decimal(q.path("percent_blocked")), 0.0), inteiro(q.path("unique_domains")),
                inteiro(q.path("forwarded")), inteiro(q.path("cached")), arredondar(decimal(q.path("frequency")), 0.0));
        var clientes = new Clientes(inteiro(resumo.path("clients").path("active")), inteiro(resumo.path("clients").path("total")));
        JsonNode g = resumo.path("gravity");
        var lista = new ListaDeBloqueio(inteiro(g.path("domains_being_blocked")), hora(g.path("last_update")).orElse(null));
        return new Resumo(bloqueio(bloqueio), consultas, clientes, lista, servidoresDns(upstreams),
                contagens(q.path("types")), contagens(q.path("status")), historico(historico));
    }

    static List<ServidorDns> servidoresDns(JsonNode n) {
        return n.path("upstreams").values().stream().map(u -> {
            Double resposta = decimal(u.path("statistics").path("response"));
            String ip = texto(u.path("ip"));
            String nome = texto(u.path("name"));
            Long porta = u.path("port").isNumber() ? u.path("port").asLong() : null;
            return new ServidorDns(nome != null ? nome : ip, ip, porta == null || porta < 0 ? null : porta.intValue(),
                    inteiro(u.path("count")), resposta == null ? null : arredondar(resposta * MILISSEGUNDOS, null));
        }).toList();
    }

    static List<PontoHistorico> historico(JsonNode n) {
        return n.path("history").values().stream().map(p -> new PontoHistorico(hora(p.path("timestamp")).orElse(null),
                inteiro(p.path("total")), inteiro(p.path("blocked")), inteiro(p.path("cached")),
                inteiro(p.path("forwarded")))).toList();
    }

    static List<ItemRanking> dominios(JsonNode n) {
        return n.path("domains").values().stream()
                .map(d -> new ItemRanking(texto(d.path("domain")), null, inteiro(d.path("count")))).toList();
    }

    static List<ItemRanking> clientes(JsonNode n) {
        return n.path("clients").values().stream().map(c -> {
            String ip = texto(c.path("ip"));
            String nome = texto(c.path("name"));
            return new ItemRanking(nome == null || nome.isBlank() ? ip : nome, ip, inteiro(c.path("count")));
        }).toList();
    }

    static PaginaConsultas consultas(JsonNode n) {
        List<Consulta> consultas = n.path("queries").values().stream().map(c -> {
            String situacao = texto(c.path("status"));
            Double ms = decimal(c.path("reply").path("time"));
            return new Consulta(inteiro(c.path("id")), hora(c.path("time")).orElse(null), texto(c.path("type")),
                    texto(c.path("domain")), texto(c.path("cname")), situacao, SITUACOES_BLOQUEADAS.contains(situacao),
                    texto(c.path("client").path("ip")), texto(c.path("client").path("name")),
                    texto(c.path("reply").path("type")), ms == null || ms <= 0 ? null : arredondar(ms * MILISSEGUNDOS, null),
                    texto(c.path("upstream")));
        }).toList();
        Long cursor = n.path("cursor").isNumber() ? n.path("cursor").asLong() : null;
        return new PaginaConsultas(consultas, cursor, inteiro(n.path("recordsTotal")), inteiro(n.path("recordsFiltered")));
    }

    static List<Aparelho> aparelhos(JsonNode n) {
        return n.path("devices").values().stream().map(d -> new Aparelho(inteiro(d.path("id")), texto(d.path("hwaddr")),
                texto(d.path("macVendor")), texto(d.path("interface")), hora(d.path("firstSeen")).orElse(null),
                hora(d.path("lastQuery")).orElse(null), inteiro(d.path("numQueries")),
                d.path("ips").values().stream().map(i -> new EnderecoAparelho(texto(i.path("ip")),
                        texto(i.path("name")), hora(i.path("lastSeen")).orElse(null))).toList())).toList();
    }

    static List<Versao> versoes(JsonNode n) {
        JsonNode v = n.path("version");
        return COMPONENTES.stream().map(c -> {
            String instalada = texto(v.path(c).path("local").path("version"));
            String disponivel = texto(v.path(c).path("remote").path("version"));
            boolean atualizar = instalada != null && disponivel != null && !instalada.equals(disponivel);
            return new Versao(c.equals("ftl") ? "FTL" : c.equals("web") ? "Web" : "Core", instalada, disponivel, atualizar);
        }).toList();
    }

    static Uso uso(JsonNode sistema, JsonNode sensores) {
        JsonNode s = sistema.path("system");
        return new Uso(inteiro(s.path("uptime")), arredondar(decimal(s.path("memory").path("ram").path("%used")), null),
                arredondar(decimal(s.path("cpu").path("%cpu")), null),
                s.path("cpu").path("load").path("raw").values().stream().map(c -> arredondar(decimal(c), null)).toList(),
                arredondar(decimal(s.path("ftl").path("%mem")), null), arredondar(decimal(s.path("ftl").path("%cpu")), null),
                arredondar(decimal(sensores.path("sensors").path("cpu_temp")), null));
    }

    static List<Mensagem> mensagens(JsonNode n) {
        return n.path("messages").values().stream().map(m -> new Mensagem(inteiro(m.path("id")),
                hora(m.path("timestamp")).orElse(null), texto(m.path("type")), texto(m.path("plain")))).toList();
    }

    static BancoDeConsultas banco(JsonNode n) {
        long consultas = n.path("queries_disk").isNumber() ? inteiro(n.path("queries_disk")) : inteiro(n.path("queries"));
        JsonNode desde = n.path("earliest_timestamp_disk").isNumber() ? n.path("earliest_timestamp_disk") : n.path("earliest_timestamp");
        return new BancoDeConsultas(inteiro(n.path("size")), consultas, hora(desde).orElse(null));
    }

    static Integer nivelDePrivacidade(JsonNode ftl) {
        JsonNode nivel = ftl.path("ftl").path("privacy_level");
        return nivel.isNumber() ? nivel.asInt() : null;
    }

    private static Map<String, Long> contagens(JsonNode n) {
        Map<String, Long> contagens = new LinkedHashMap<>();
        n.properties().forEach(e -> {
            long quantidade = inteiro(e.getValue());
            if (quantidade > 0) contagens.put(e.getKey(), quantidade);
        });
        return contagens;
    }

    private static Double arredondar(Double valor, Double seVazio) {
        return valor == null ? seVazio : Math.round(valor * 10) / 10.0;
    }
}

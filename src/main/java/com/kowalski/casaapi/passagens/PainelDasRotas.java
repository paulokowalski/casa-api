package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.PassagensRepository.AlertaEnviado;
import com.kowalski.casaapi.passagens.PassagensRepository.PrecosDoTrecho;
import com.kowalski.casaapi.passagens.PassagensRepository.Robo;
import com.kowalski.casaapi.passagens.PassagensRepository.SomaDoTrecho;
import com.kowalski.casaapi.passagens.PassagensResponse.Alerta;
import com.kowalski.casaapi.passagens.PassagensResponse.Faixa;
import com.kowalski.casaapi.passagens.PassagensResponse.Ponto;
import com.kowalski.casaapi.passagens.PassagensResponse.Serie;
import com.kowalski.casaapi.passagens.Trecho.Par;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.IntSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class PainelDasRotas {

    private static final Duration PRAZO_MINIMO_SEM_PRECO = Duration.ofHours(24);
    private static final int INTERVALOS_SEM_PRECO = 4;

    private record Item(RotaMonitorada rota, ViagensDaRota viagens) {
    }

    private record Soma(long total, long buscas) {
        Soma mais(Soma outra) {
            return new Soma(total + outra.total, buscas + outra.buscas);
        }
    }

    private final Map<String, Item> itens = new LinkedHashMap<>();
    private final Robo robo;
    private final LocalDate hoje;
    private final Instant agora;

    PainelDasRotas(List<RotaMonitorada> rotas, Robo robo, LocalDate hoje, Instant agora) {
        rotas.forEach(r -> itens.put(r.configuracao().nome(), new Item(r, new ViagensDaRota(r.configuracao(), hoje))));
        this.robo = robo;
        this.hoje = hoje;
        this.agora = agora;
    }

    List<Map<String, Object>> rotas(List<SomaDoTrecho> somas) {
        Map<String, Map<LocalDate, Integer>> menoresPorRota = menoresDeCadaDia(somas);
        return itens.entrySet().stream().map(entrada -> {
            Item item = entrada.getValue();
            Map<String, Object> json = new LinkedHashMap<>(item.rota().json());
            json.put("vencida", item.viagens().vencida());
            json.put("primeiraIda", item.viagens().primeiraIda().orElse(null));
            json.put("trintaDias", Optional.ofNullable(menoresPorRota.get(entrada.getKey()))
                    .map(menores -> faixa(menores.values())).orElse(null));
            json.put("validadeMinutos", validadeDoPreco(item).toMinutes());
            return json;
        }).toList();
    }

    List<Serie> series(List<PrecosDoTrecho> precos, List<SomaDoTrecho> somas, Map<Trecho, List<Ponto>> pontos) {
        Map<Par, Soma> medias = somasDosPares(somas);
        return precos.stream().filter(p -> valeParaARota(p.trecho())).map(p -> {
            Trecho t = p.trecho();
            Soma soma = medias.getOrDefault(t.par(), new Soma(0, 0));
            return new Serie(t.rota(), t.origem(), t.destino(), t.ida(), t.volta(), p.url(),
                    pontos.getOrDefault(t, List.of()), p.ultimo(), recente(t.rota(), p.ultimo()), p.minimo(), p.maximo(),
                    media(soma).orElse(null), soma.buscas(), p.buscas());
        }).toList();
    }

    Optional<Integer> media(Par par, List<SomaDoTrecho> somas) {
        return Optional.ofNullable(somasDosPares(somas).get(par)).flatMap(this::media);
    }

    List<Alerta> alertas(List<AlertaEnviado> enviados, List<Serie> series) {
        Map<Trecho, Integer> precosDeAgora = new HashMap<>();
        series.stream().filter(Serie::recente).forEach(s -> precosDeAgora.put(
                new Trecho(s.rota(), s.origem(), s.destino(), s.ida(), s.volta()), s.ultimo().preco()));
        return enviados.stream().map(a -> {
            Trecho t = a.trecho();
            Integer precoAgora = valeParaAConfiguracaoAtual(a) ? precosDeAgora.get(t) : null;
            return new Alerta(t.rota(), t.origem(), t.destino(), t.ida(), t.volta(), a.preco(), a.em(),
                    precoAgora != null && precoAgora <= a.preco() ? precoAgora : null);
        }).toList();
    }

    Optional<OffsetDateTime> semPrecoDesde(OffsetDateTime ultimoPreco) {
        Duration quatroIntervalos = robo.intervalo().multipliedBy(INTERVALOS_SEM_PRECO);
        Duration prazo = quatroIntervalos.compareTo(PRAZO_MINIMO_SEM_PRECO) > 0 ? quatroIntervalos : PRAZO_MINIMO_SEM_PRECO;
        Instant limite = agora.minus(prazo);
        if (ultimoPreco != null && !ultimoPreco.toInstant().isBefore(limite)) return Optional.empty();
        return itens.values().stream()
                .filter(i -> i.rota().configuracao().ativa() && !i.viagens().vencida())
                .map(i -> i.rota().atualizadoEm())
                .filter(desde -> desde.toInstant().isBefore(limite))
                .min(OffsetDateTime::compareTo)
                .map(desde -> ultimoPreco == null ? desde : ultimoPreco);
    }

    private boolean valeParaARota(Trecho trecho) {
        return Optional.ofNullable(itens.get(trecho.rota())).filter(i -> i.viagens().inclui(trecho)).isPresent();
    }

    private boolean valeParaAConfiguracaoAtual(AlertaEnviado alerta) {
        return Optional.ofNullable(itens.get(alerta.trecho().rota())).map(Item::rota)
                .filter(r -> r.precosDesde() == null || !alerta.em().isBefore(r.precosDesde())).isPresent();
    }

    private boolean recente(String rota, Ponto ultimo) {
        return !ultimo.em().toInstant().isBefore(agora.minus(validadeDoPreco(itens.get(rota))));
    }

    private Duration validadeDoPreco(Item item) {
        return item.viagens().validadeDoPreco(robo.intervalo(), Robo.BUSCAS_POR_RODADA);
    }

    private Map<String, Map<LocalDate, Integer>> menoresDeCadaDia(List<SomaDoTrecho> somas) {
        Map<String, Map<LocalDate, Integer>> porRota = new HashMap<>();
        somas.stream().filter(s -> s.trecho().ida().isAfter(hoje) && valeParaARota(s.trecho()))
                .forEach(s -> porRota.computeIfAbsent(s.trecho().rota(), _ -> new HashMap<>())
                        .merge(s.dia(), s.menor(), Math::min));
        return porRota;
    }

    private static Faixa faixa(Collection<Integer> menores) {
        IntSummaryStatistics resumo = menores.stream().mapToInt(Integer::intValue).summaryStatistics();
        return new Faixa(resumo.getMin(), resumo.getMax(), (int) Math.round(resumo.getAverage()), menores.size());
    }

    private Map<Par, Soma> somasDosPares(List<SomaDoTrecho> somas) {
        Map<Par, Soma> porPar = new HashMap<>();
        somas.stream().filter(s -> valeParaARota(s.trecho()))
                .forEach(s -> porPar.merge(s.trecho().par(), new Soma(s.total(), s.buscas()), Soma::mais));
        return porPar;
    }

    private Optional<Integer> media(Soma soma) {
        if (soma.buscas() < Robo.MINIMO_DA_MEDIA) return Optional.empty();
        return Optional.of((int) Math.round((double) soma.total() / soma.buscas()));
    }
}

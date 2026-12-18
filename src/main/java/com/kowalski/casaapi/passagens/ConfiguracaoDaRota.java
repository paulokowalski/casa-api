package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Data;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Janela;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class ConfiguracaoDaRota {

    private static final Pattern IATA = Pattern.compile("[A-Z]{3}");
    static final int MAX_AEROPORTOS = 5;
    static final int MAX_DIAS_JANELA = 366;

    private ConfiguracaoDaRota() {
    }

    private static final int QUEDA_PADRAO_PCT = 25;
    private static final int MAX_PASSAGEIROS = 9;

    private record Passageiros(int adultos, int criancas, int bebesAssento, int bebesColo) {
    }

    public static Map<String, Object> validar(RotaPassagemInput in) {
        List<String> origem = aeroportos(in.origem(), "origem");
        List<String> destino = aeroportos(in.destino(), "destino");
        if (origem.stream().anyMatch(destino::contains)) {
            throw new RegraDeNegocioException("Origem e destino não podem ter o mesmo aeroporto");
        }
        boolean temDatas = in.datas() != null && !in.datas().isEmpty();
        if (temDatas == (in.janela() != null)) {
            throw new RegraDeNegocioException("Informe datas fixas ou um período flexível (um dos dois)");
        }
        List<Map<String, Object>> datas = temDatas ? datas(in.datas()) : new ArrayList<>();
        Map<String, Object> janela = temDatas ? null : janela(in.janela());
        boolean somenteIda = temDatas ? datas.stream().allMatch(m -> m.get("volta") == null) : !janela.containsKey("duracao");
        Passageiros p = passageiros(in);

        Map<String, Object> cfg = new LinkedHashMap<>();
        cfg.put("nome", in.nome());
        cfg.put("ativa", in.ativa() == null || in.ativa());
        cfg.put("origem", origem);
        cfg.put("destino", destino);
        cfg.put("datas", datas);
        cfg.put("janela", janela);
        cfg.put("somenteIda", somenteIda);
        cfg.put("precoAlvo", in.precoAlvo());
        cfg.put("maxEscalas", in.maxEscalas());
        cfg.put("quedaPct", in.quedaPct() == null ? QUEDA_PADRAO_PCT : in.quedaPct());
        cfg.put("adultos", p.adultos());
        cfg.put("criancas", p.criancas());
        cfg.put("bebesAssento", p.bebesAssento());
        cfg.put("bebesColo", p.bebesColo());
        return cfg;
    }

    private static List<Map<String, Object>> datas(List<Data> datasInformadas) {
        List<Map<String, Object>> datas = new ArrayList<>();
        for (Data d : datasInformadas) {
            if (d.volta() != null && d.volta().isBefore(d.ida())) {
                throw new RegraDeNegocioException("A volta não pode ser antes da ida");
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ida", d.ida().toString());
            m.put("volta", d.volta() == null ? null : d.volta().toString());
            datas.add(m);
        }
        return datas;
    }

    private static Passageiros passageiros(RotaPassagemInput in) {
        var p = new Passageiros(in.adultos() == null ? 1 : in.adultos(), in.criancas() == null ? 0 : in.criancas(),
                in.bebesAssento() == null ? 0 : in.bebesAssento(), in.bebesColo() == null ? 0 : in.bebesColo());
        if (p.adultos() + p.criancas() + p.bebesAssento() + p.bebesColo() > MAX_PASSAGEIROS) {
            throw new RegraDeNegocioException("No máximo " + MAX_PASSAGEIROS + " passageiros no total");
        }
        if (p.bebesColo() > p.adultos()) throw new RegraDeNegocioException("Cada bebê no colo precisa de um adulto");
        return p;
    }

    private static Map<String, Object> janela(Janela j) {
        if (j.fim().isBefore(j.inicio())) throw new RegraDeNegocioException("O fim do período não pode ser antes do início");
        if (j.inicio().plusDays(MAX_DIAS_JANELA).isBefore(j.fim())) {
            throw new RegraDeNegocioException("O período pode ter no máximo " + MAX_DIAS_JANELA + " dias");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("inicio", j.inicio().toString());
        m.put("fim", j.fim().toString());
        m.put("passoDias", j.passoDias() == null ? 1 : j.passoDias());
        if (j.duracao() != null && !j.duracao().isEmpty()) {
            if (j.duracao().size() != 2 || j.duracao().stream().anyMatch(java.util.Objects::isNull)) {
                throw new RegraDeNegocioException("Duração da viagem: informe o mínimo e o máximo de dias");
            }
            int min = faixa(j.duracao().get(0), 1, 60, "Duração mínima");
            int max = faixa(j.duracao().get(1), 1, 60, "Duração máxima");
            if (max < min) throw new RegraDeNegocioException("A duração máxima não pode ser menor que a mínima");
            m.put("duracao", List.of(min, max));
        }
        if (j.diasSemana() != null && !j.diasSemana().isEmpty()) {
            m.put("diasSemana", j.diasSemana().stream().distinct().sorted().toList());
        }
        return m;
    }

    private static List<String> aeroportos(List<String> codigos, String campo) {
        if (codigos == null) codigos = List.of();
        LinkedHashSet<String> r = new LinkedHashSet<>();
        for (String c : codigos) {
            String v = c == null ? "" : c.trim().toUpperCase();
            if (v.isEmpty()) continue;
            if (!IATA.matcher(v).matches()) {
                throw new RegraDeNegocioException("Aeroporto inválido em " + campo + ": \"" + c + "\" (use o código de 3 letras, ex.: GRU)");
            }
            r.add(v);
        }
        if (r.isEmpty()) throw new RegraDeNegocioException("Informe pelo menos um aeroporto de " + campo);
        if (r.size() > MAX_AEROPORTOS) throw new RegraDeNegocioException("No máximo " + MAX_AEROPORTOS + " aeroportos de " + campo);
        return List.copyOf(r);
    }

    private static Integer faixa(Integer v, int min, int max, String campo) {
        if (v == null) return null;
        if (v < min || v > max) throw new RegraDeNegocioException(campo + " deve ficar entre " + min + " e " + max);
        return v;
    }
}

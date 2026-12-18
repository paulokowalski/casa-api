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

    public static Map<String, Object> validar(RotaPassagemInput in) {
        String nome = in.nome();
        List<String> origem = aeroportos(in.origem(), "origem");
        List<String> destino = aeroportos(in.destino(), "destino");
        if (origem.stream().anyMatch(destino::contains)) {
            throw new RegraDeNegocioException("Origem e destino não podem ter o mesmo aeroporto");
        }

        boolean temDatas = in.datas() != null && !in.datas().isEmpty();
        if (temDatas == (in.janela() != null)) {
            throw new RegraDeNegocioException("Informe datas fixas ou um período flexível (um dos dois)");
        }
        List<Map<String, Object>> datas = new ArrayList<>();
        Map<String, Object> janela = null;
        boolean somenteIda;
        if (temDatas) {
            for (Data d : in.datas()) {
                if (d.volta() != null && d.volta().isBefore(d.ida())) {
                    throw new RegraDeNegocioException("A volta não pode ser antes da ida");
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("ida", d.ida().toString());
                m.put("volta", d.volta() == null ? null : d.volta().toString());
                datas.add(m);
            }
            somenteIda = datas.stream().allMatch(m -> m.get("volta") == null);
        } else {
            janela = janela(in.janela());
            somenteIda = !janela.containsKey("duracao");
        }

        int quedaPct = in.quedaPct() == null ? 25 : in.quedaPct();
        int adultos = in.adultos() == null ? 1 : in.adultos();
        int criancas = in.criancas() == null ? 0 : in.criancas();
        int bebesAssento = in.bebesAssento() == null ? 0 : in.bebesAssento();
        int bebesColo = in.bebesColo() == null ? 0 : in.bebesColo();
        if (adultos + criancas + bebesAssento + bebesColo > 9) {
            throw new RegraDeNegocioException("No máximo 9 passageiros no total");
        }
        if (bebesColo > adultos) throw new RegraDeNegocioException("Cada bebê no colo precisa de um adulto");

        Map<String, Object> cfg = new LinkedHashMap<>();
        cfg.put("nome", nome);
        cfg.put("ativa", in.ativa() == null || in.ativa());
        cfg.put("origem", origem);
        cfg.put("destino", destino);
        cfg.put("datas", datas);
        cfg.put("janela", janela);
        cfg.put("somenteIda", somenteIda);
        cfg.put("precoAlvo", in.precoAlvo());
        cfg.put("maxEscalas", in.maxEscalas());
        cfg.put("quedaPct", quedaPct);
        cfg.put("adultos", adultos);
        cfg.put("criancas", criancas);
        cfg.put("bebesAssento", bebesAssento);
        cfg.put("bebesColo", bebesColo);
        return cfg;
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

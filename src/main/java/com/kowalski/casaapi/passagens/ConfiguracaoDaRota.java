package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.passagens.RotaConfigurada.DataDaViagem;
import com.kowalski.casaapi.passagens.RotaConfigurada.Periodo;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Data;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Janela;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public final class ConfiguracaoDaRota {

    static final int MAX_AEROPORTOS = 5;
    static final int MAX_DIAS_JANELA = 366;
    private static final Pattern IATA = Pattern.compile("[A-Z]{3}");
    private static final int QUEDA_PADRAO_PCT = 25;
    private static final int MAX_PASSAGEIROS = 9;
    private static final int PASSO_PADRAO_DIAS = 1;
    private static final int DURACAO_MINIMA_DIAS = 1;
    private static final int DURACAO_MAXIMA_DIAS = 60;

    private record Passageiros(int adultos, int criancas, int bebesAssento, int bebesColo) {
    }

    private ConfiguracaoDaRota() {
    }

    public static RotaConfigurada validar(RotaPassagemInput in) {
        List<String> origem = aeroportos(in.origem(), "origem");
        List<String> destino = aeroportos(in.destino(), "destino");
        if (origem.stream().anyMatch(destino::contains)) {
            throw new RegraDeNegocioException("Origem e destino não podem ter o mesmo aeroporto");
        }
        boolean temDatas = in.datas() != null && !in.datas().isEmpty();
        if (temDatas == (in.janela() != null)) {
            throw new RegraDeNegocioException("Informe datas fixas ou um período flexível (um dos dois)");
        }
        List<DataDaViagem> datas = temDatas ? datas(in.datas()) : List.of();
        Periodo janela = temDatas ? null : janela(in.janela());
        boolean somenteIda = temDatas ? datas.stream().allMatch(d -> d.volta() == null) : janela.duracao() == null;
        Passageiros p = passageiros(in);
        return new RotaConfigurada(in.nome(), in.ativa() == null || in.ativa(), origem, destino, datas, janela, somenteIda,
                in.precoAlvo(), in.maxEscalas(), in.quedaPct() == null ? QUEDA_PADRAO_PCT : in.quedaPct(),
                p.adultos(), p.criancas(), p.bebesAssento(), p.bebesColo());
    }

    private static List<DataDaViagem> datas(List<Data> datasInformadas) {
        return datasInformadas.stream().map(d -> {
            if (d.volta() != null && d.volta().isBefore(d.ida())) {
                throw new RegraDeNegocioException("A volta não pode ser antes da ida");
            }
            return new DataDaViagem(d.ida(), d.volta());
        }).toList();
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

    private static Periodo janela(Janela j) {
        if (j.fim().isBefore(j.inicio())) throw new RegraDeNegocioException("O fim do período não pode ser antes do início");
        if (j.inicio().plusDays(MAX_DIAS_JANELA).isBefore(j.fim())) {
            throw new RegraDeNegocioException("O período pode ter no máximo " + MAX_DIAS_JANELA + " dias");
        }
        return new Periodo(j.inicio(), j.fim(), j.passoDias() == null ? PASSO_PADRAO_DIAS : j.passoDias(),
                duracao(j.duracao()).orElse(null), diasSemana(j.diasSemana()).orElse(null));
    }

    private static Optional<List<Integer>> duracao(List<Integer> duracao) {
        if (duracao == null || duracao.isEmpty()) return Optional.empty();
        if (duracao.size() != 2 || duracao.stream().anyMatch(Objects::isNull)) {
            throw new RegraDeNegocioException("Duração da viagem: informe o mínimo e o máximo de dias");
        }
        int min = dentroDaDuracao(duracao.getFirst(), "Duração mínima");
        int max = dentroDaDuracao(duracao.getLast(), "Duração máxima");
        if (max < min) throw new RegraDeNegocioException("A duração máxima não pode ser menor que a mínima");
        return Optional.of(List.of(min, max));
    }

    private static Optional<List<Integer>> diasSemana(List<Integer> dias) {
        if (dias == null || dias.isEmpty()) return Optional.empty();
        return Optional.of(dias.stream().distinct().sorted().toList());
    }

    private static List<String> aeroportos(List<String> codigos, String campo) {
        LinkedHashSet<String> validos = new LinkedHashSet<>();
        for (String c : codigos == null ? List.<String>of() : codigos) {
            String v = c == null ? "" : c.trim().toUpperCase();
            if (v.isEmpty()) continue;
            if (!IATA.matcher(v).matches()) {
                throw new RegraDeNegocioException("Aeroporto inválido em " + campo + ": \"" + c + "\" (use o código de 3 letras, ex.: GRU)");
            }
            validos.add(v);
        }
        if (validos.isEmpty()) throw new RegraDeNegocioException("Informe pelo menos um aeroporto de " + campo);
        if (validos.size() > MAX_AEROPORTOS) throw new RegraDeNegocioException("No máximo " + MAX_AEROPORTOS + " aeroportos de " + campo);
        return List.copyOf(validos);
    }

    private static int dentroDaDuracao(int dias, String campo) {
        if (dias < DURACAO_MINIMA_DIAS || dias > DURACAO_MAXIMA_DIAS) {
            throw new RegraDeNegocioException(campo + " deve ficar entre " + DURACAO_MINIMA_DIAS + " e " + DURACAO_MAXIMA_DIAS);
        }
        return dias;
    }
}

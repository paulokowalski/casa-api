package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Alerta;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Aparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.DiaDoAparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Nivel;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Periodo;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Ponto;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ResumoDia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.TipoAlerta;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

final class AnaliseDoAr {

    static final Duration DESATUALIZADO = Duration.ofMinutes(3);
    static final int FOLGA_MIN = 2;
    static final long MINUTOS_PARA_ALERTAR_MAXIMO = 60;
    static final long MINUTOS_PARA_ALERTAR_SEM_CONEXAO = 15;
    static final long MINUTOS_PARA_HISTORICO = 600;
    static final double AJUSTE_MINIMO_RECOMENDADO = 24.0;
    private static final double WATT_MINUTOS_POR_KWH = 60_000;
    private static final Set<String> MODOS_QUE_RESFRIAM = Set.of("cool", "dry");
    private static final String DESLIGADO = "off";
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private AnaliseDoAr() {
    }

    static List<Aparelho> aparelhos(List<Minuto> minutos, LocalDateTime agora) {
        return porAparelho(minutos).values().stream()
                .map(m -> aparelho(m, agora))
                .sorted(Comparator.comparing(Aparelho::nome))
                .toList();
    }

    static List<Alerta> alertas(List<Aparelho> aparelhos, LocalDateTime agora) {
        List<Alerta> r = new ArrayList<>();
        for (Aparelho a : aparelhos) r.addAll(alertasDe(a, agora));
        return r.stream().sorted(Comparator.comparing(Alerta::nivel)).toList();
    }

    static List<Periodo> periodosNoMaximo(List<Minuto> minutos) {
        List<Periodo> r = new ArrayList<>();
        LocalDateTime inicio = null;
        LocalDateTime ultimo = null;
        long contados = 0;
        for (Minuto m : minutos) {
            boolean noMaximo = m.esforco() == Esforco.MAXIMO;
            if (noMaximo && inicio != null && emendado(ultimo, m.em())) {
                ultimo = m.em();
                contados++;
                continue;
            }
            if (inicio != null) r.add(new Periodo(inicio, ultimo.plusMinutes(1), contados));
            inicio = noMaximo ? m.em() : null;
            ultimo = noMaximo ? m.em() : null;
            contados = noMaximo ? 1 : 0;
        }
        if (inicio != null) r.add(new Periodo(inicio, ultimo.plusMinutes(1), contados));
        return r;
    }

    static Optional<DiaDoAparelho> dia(LocalDate data, List<Minuto> minutos) {
        if (minutos.isEmpty()) return Optional.empty();
        Leitura ultima = minutos.getLast().leitura();
        long ligado = minutos.stream().filter(Minuto::ligado).count();
        long noMaximo = minutos.stream().filter(m -> m.esforco() == Esforco.MAXIMO).count();
        Double menorAjustado = minutos.stream().filter(Minuto::ligado).map(m -> m.leitura().ajustado())
                .filter(Objects::nonNull).min(Double::compare).orElse(null);
        Double maiorAmbiente = minutos.stream().map(m -> m.leitura().ambiente())
                .filter(Objects::nonNull).max(Double::compare).orElse(null);
        ResumoDia resumo = new ResumoDia(data, ultima.aparelho(), nome(ultima), ligado, noMaximo, minutos.size(),
                menorAjustado, maiorAmbiente, kwh(minutos).orElse(null),
                minutos.stream().filter(Minuto::semPotencia).count());
        return Optional.of(new DiaDoAparelho(resumo, periodosNoMaximo(minutos), minutos.stream().map(AnaliseDoAr::ponto).toList()));
    }

    static Map<String, List<Minuto>> porAparelho(List<Minuto> minutos) {
        Map<String, List<Minuto>> r = new LinkedHashMap<>();
        for (Minuto m : minutos) r.computeIfAbsent(m.leitura().aparelho(), _ -> new ArrayList<>()).add(m);
        return r;
    }

    static Double referencia(Double historico, long minutosComPotencia, Double nominal) {
        return historico != null && minutosComPotencia >= MINUTOS_PARA_HISTORICO ? historico : nominal;
    }

    private static Aparelho aparelho(List<Minuto> minutos, LocalDateTime agora) {
        Minuto ultimo = minutos.getLast();
        Leitura l = ultimo.leitura();
        LocalDate hoje = agora.toLocalDate();
        long ligadoHoje = minutos.stream().filter(m -> m.ligado() && m.em().toLocalDate().equals(hoje)).count();
        Double kwhHoje = kwh(minutos.stream().filter(m -> m.em().toLocalDate().equals(hoje)).toList()).orElse(null);
        boolean desatualizado = Duration.between(ultimo.recebidoEm(), agora).compareTo(DESATUALIZADO) > 0;
        List<Minuto> estado = estadoAtual(minutos);
        return new Aparelho(l.aparelho(), nome(l), l.modo(), ultimo.ligado(), l.ajustado(), l.ambiente(), l.filtro(),
                ultimo.esforco(), ultimo.recebidoEm(), desatualizado,
                estado.getFirst().em(), minutos.stream().allMatch(m -> continuaNoEstado(m, ultimo)), ligadoHoje, minutosNoMaximo(minutos),
                ultimo.semConexao() ? minutosSeguidos(estado) : 0,
                l.potencia(), kwhHoje, null, null, null, null, null);
    }

    private static List<Minuto> estadoAtual(List<Minuto> minutos) {
        Minuto ultimo = minutos.getLast();
        int inicio = minutos.size() - 1;
        for (int i = inicio; i >= 0 && continuaNoEstado(minutos.get(i), ultimo); i--) {
            boolean lacuna = !emendado(minutos.get(i).em(), minutos.get(inicio).em());
            if (ultimo.semConexao() && lacuna) break;
            if (minutos.get(i).semConexao() == ultimo.semConexao()) inicio = i;
        }
        return minutos.subList(inicio, minutos.size());
    }

    private static boolean continuaNoEstado(Minuto minuto, Minuto ultimo) {
        if (ultimo.semConexao()) return minuto.semConexao();
        return minuto.semConexao() || minuto.ligado() == ultimo.ligado();
    }

    private static long minutosSeguidos(List<Minuto> estado) {
        return Duration.between(estado.getFirst().em(), estado.getLast().em()).toMinutes() + 1;
    }

    private static long minutosNoMaximo(List<Minuto> minutos) {
        if (minutos.getLast().esforco() != Esforco.MAXIMO) return 0;
        LocalDateTime fim = minutos.getLast().em();
        LocalDateTime inicio = fim;
        for (Minuto m : minutos.reversed()) {
            if (m.esforco() != Esforco.MAXIMO || !emendado(m.em(), inicio)) break;
            inicio = m.em();
        }
        return Duration.between(inicio, fim).toMinutes() + 1;
    }

    private static List<Alerta> alertasDe(Aparelho a, LocalDateTime agora) {
        List<Alerta> r = new ArrayList<>();
        if (a.naoDesligouEm() != null && !DESLIGADO.equals(a.modo())) {
            r.add(new Alerta(a.aparelho(), a.nome(), Nivel.CRITICO, TipoAlerta.NAO_DESLIGOU,
                    a.nome() + ": não desligou às " + hora(a.naoDesligouEm()),
                    "Confira o aparelho ou desligue pela tela.", a.naoDesligouEm()));
        }
        if (a.desatualizado()) {
            r.add(new Alerta(a.aparelho(), a.nome(), Nivel.AVISO, TipoAlerta.SEM_LEITURA,
                    a.nome() + ": sem leitura do Home Assistant",
                    "A última leitura chegou às %s. Confira se o ar e o Home Assistant estão conectados."
                            .formatted(hora(a.recebidoEm())), a.recebidoEm()));
            return r;
        }
        if (a.minutosSemConexao() >= MINUTOS_PARA_ALERTAR_SEM_CONEXAO) {
            r.add(new Alerta(a.aparelho(), a.nome(), Nivel.AVISO, TipoAlerta.SEM_CONEXAO,
                    a.nome() + ": sem conexão há " + duracao(a.minutosSemConexao()),
                    "Confira se o ar está na tomada e no Wi-Fi.", a.desde()));
        }
        if (a.minutosNoMaximo() >= MINUTOS_PARA_ALERTAR_MAXIMO) {
            r.add(new Alerta(a.aparelho(), a.nome(), Nivel.CRITICO, TipoAlerta.COMPRESSOR_NO_MAXIMO,
                    a.nome() + ": compressor no máximo há " + duracao(a.minutosNoMaximo()),
                    detalheDoMaximo(a),
                    agora.minusMinutes(a.minutosNoMaximo())));
        }
        if (MODOS_QUE_RESFRIAM.contains(a.modo()) && a.ajustado() != null && a.ajustado() < AJUSTE_MINIMO_RECOMENDADO) {
            r.add(new Alerta(a.aparelho(), a.nome(), Nivel.AVISO, TipoAlerta.AJUSTE_BAIXO,
                    a.nome() + ": ajustado em " + graus(a.ajustado()),
                    "Cada grau abaixo de 24 °C aumenta o consumo em cerca de 7%.", null));
        }
        if (ligadoDemais(a, agora)) {
            r.add(new Alerta(a.aparelho(), a.nome(), Nivel.AVISO, TipoAlerta.LIGADO_DEMAIS,
                    a.nome() + ": ligado há " + duracao(minutosLigado(a, agora)),
                    "Passou do limite de %d h escolhido para este ar.".formatted(a.limiteLigadoHoras()), a.desde()));
        }
        return r;
    }

    private static boolean ligadoDemais(Aparelho a, LocalDateTime agora) {
        return a.ligado() && a.limiteLigadoHoras() != null && a.desligaEm() == null
                && minutosLigado(a, agora) >= Duration.ofHours(a.limiteLigadoHoras()).toMinutes();
    }

    private static long minutosLigado(Aparelho a, LocalDateTime agora) {
        return Duration.between(a.desde(), agora).toMinutes();
    }

    private static String detalheDoMaximo(Aparelho a) {
        String ambiente = a.ambiente() == null ? "Ambiente sem leitura" : "Ambiente em " + graus(a.ambiente());
        String ajustado = a.ajustado() == null ? "ajustado sem leitura" : "ajustado em " + graus(a.ajustado());
        String dica = a.ambiente() == null ? "Suba o ajustado um pouco"
                : "Deixe o ajustado perto de %d °C".formatted(Math.round(a.ambiente()));
        return "%s e %s. %s para aliviar o compressor e o consumo.".formatted(ambiente, ajustado, dica);
    }

    private static Ponto ponto(Minuto m) {
        Leitura l = m.leitura();
        Integer ligado = m.ligado() ? 1 : 0;
        return new Ponto("%02d:%02d".formatted(m.em().getHour(), m.em().getMinute()), m.semConexao() ? null : ligado,
                l.ajustado(), l.ambiente(), m.esforco(), l.potencia());
    }

    private static Optional<Double> kwh(List<Minuto> minutos) {
        List<Double> potencias = minutos.stream().map(m -> m.leitura().potencia()).filter(Objects::nonNull).toList();
        if (potencias.isEmpty()) return Optional.empty();
        double wattMinutos = potencias.stream().mapToDouble(Double::doubleValue).sum();
        return Optional.of(Math.round(wattMinutos / WATT_MINUTOS_POR_KWH * 100) / 100.0);
    }

    private static boolean emendado(LocalDateTime anterior, LocalDateTime seguinte) {
        return !seguinte.isAfter(anterior.plusMinutes(FOLGA_MIN + 1L));
    }

    private static String nome(Leitura l) {
        return l.nome() == null || l.nome().isBlank() ? l.aparelho() : l.nome();
    }

    private static String duracao(long minutos) {
        return minutos < 60 ? minutos + " min" : "%dh%02d".formatted(minutos / 60, minutos % 60);
    }

    private static String graus(Double v) {
        return String.format(PT_BR, "%.1f °C", v);
    }

    private static String hora(LocalDateTime t) {
        return "%02d:%02d".formatted(t.getHour(), t.getMinute());
    }
}

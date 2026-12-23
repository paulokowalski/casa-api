package com.kowalski.casaapi.crescimento.vacina;

import com.kowalski.casaapi.crescimento.vacina.CatalogoVacinas.Dose;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.DoseResponse;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.SituacaoVacina;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class CalculoDasDoses {

    static final int DIAS_TOLERANCIA = 30;
    static final int DIAS_PROXIMA = 30;
    static final String PREFIXO_EXTRA = "extra-";

    private static final Pattern NOME_DE_GRIPE = Pattern.compile("gripe|influenza(?!e)", Pattern.CASE_INSENSITIVE);
    private static final String REGISTRADA_EM_OUTRAS = "registrada em Outras vacinas";

    private record Previsao(LocalDate data, LocalDate maisCedo, String explicacao, boolean aguardaAnterior) {
    }

    private final LocalDate nascimento;
    private final LocalDate hoje;
    private final Map<String, VacinaAplicada> registradas;
    private final Map<String, VacinaAplicada> gripesDeOutras;
    private final Map<String, Previsao> previsoes = new HashMap<>();

    CalculoDasDoses(LocalDate nascimento, List<VacinaAplicada> aplicadas, LocalDate hoje) {
        this.nascimento = nascimento;
        this.hoje = hoje;
        this.registradas = aplicadas.stream().collect(Collectors.toMap(VacinaAplicada::getVacinaId, v -> v, (a, _) -> a));
        this.gripesDeOutras = distribuirGripes(aplicadas);
        CatalogoVacinas.DOSES.forEach(d -> previsoes.put(d.id(), prever(d)));
    }

    List<DoseResponse> todas() {
        return CatalogoVacinas.DOSES.stream().map(this::dose).toList();
    }

    DoseResponse dose(Dose d) {
        VacinaAplicada v = aplicada(d);
        if (v != null) {
            String origem = gripesDeOutras.containsKey(d.id()) ? REGISTRADA_EM_OUTRAS : null;
            return new DoseResponse(d.id(), d.vacina(), d.dose(), d.meses(), naIdade(d), limite(d), SituacaoVacina.APLICADA,
                    v.getAplicadaEm(), v.getLote(), v.getLocal(), origem, false);
        }
        Previsao p = previsoes.get(d.id());
        boolean encerrada = prazoEncerrado(d);
        return new DoseResponse(d.id(), d.vacina(), d.dose(), d.meses(), p.data(), limite(d),
                encerrada ? SituacaoVacina.PRAZO_ENCERRADO : situacao(p), null, null, null,
                encerrada ? null : p.explicacao(), !encerrada && p.aguardaAnterior());
    }

    private Map<String, VacinaAplicada> distribuirGripes(List<VacinaAplicada> aplicadas) {
        Deque<VacinaAplicada> gripes = aplicadas.stream().filter(CalculoDasDoses::ehGripeDeOutras)
                .sorted(Comparator.comparing(VacinaAplicada::getAplicadaEm)).collect(Collectors.toCollection(ArrayDeque::new));
        Map<String, VacinaAplicada> ocupadas = new HashMap<>();
        for (Dose d : CatalogoVacinas.DOSES) {
            if (gripes.isEmpty()) break;
            if (d.ehGripe() && !registradas.containsKey(d.id())) ocupadas.put(d.id(), gripes.removeFirst());
        }
        return ocupadas;
    }

    private static boolean ehGripeDeOutras(VacinaAplicada v) {
        return v.getVacinaId().startsWith(PREFIXO_EXTRA) && v.getNome() != null && NOME_DE_GRIPE.matcher(v.getNome()).find();
    }

    private Previsao prever(Dose dose) {
        LocalDate naIdade = naIdade(dose);
        Dose anterior = anteriorQueConta(dose);
        if (anterior == null) return naData(naIdade, null);

        Period intervalo = dose.intervalo();
        VacinaAplicada tomada = aplicada(anterior);
        if (tomada != null) return depoisDa(anterior, tomada.getAplicadaEm(), naIdade, intervalo);

        Previsao daAnterior = previsoes.get(anterior.id());
        boolean dataDesconhecida = daAnterior.aguardaAnterior() || daAnterior.data().isBefore(hoje);
        if (!dataDesconhecida) return depoisDa(anterior, daAnterior.data(), naIdade, intervalo);

        LocalDate maisCedo = daAnterior.maisCedo().plus(intervalo);
        return maisCedo.isAfter(naIdade) ? new Previsao(naIdade, maisCedo, explicar(intervalo), true) : naData(naIdade, null);
    }

    private Dose anteriorQueConta(Dose dose) {
        Dose anterior = anteriorDe(dose);
        while (anterior != null && aplicada(anterior) == null && prazoEncerrado(anterior)) anterior = anteriorDe(anterior);
        return anterior;
    }

    private static Dose anteriorDe(Dose dose) {
        return dose.anterior() == null ? null : CatalogoVacinas.dose(dose.anterior()).orElseThrow();
    }

    private Previsao depoisDa(Dose anterior, LocalDate dataDaAnterior, LocalDate naIdade, Period intervalo) {
        LocalDate comIntervalo = dataDaAnterior.plus(intervalo);
        boolean anteriorNoTempo = !dataDaAnterior.isAfter(naIdade(anterior));
        return anteriorNoTempo || !comIntervalo.isAfter(naIdade) ? naData(naIdade, null) : naData(comIntervalo, explicar(intervalo));
    }

    private Previsao naData(LocalDate data, String explicacao) {
        return new Previsao(data, data.isAfter(hoje) ? data : hoje, explicacao, false);
    }

    private static String explicar(Period intervalo) {
        String tempo = intervalo.getDays() > 0 ? intervalo.getDays() + " dias" : intervalo.toTotalMonths() + " meses";
        return tempo + " depois da dose anterior";
    }

    private SituacaoVacina situacao(Previsao p) {
        if (p.aguardaAnterior() || p.data().isAfter(hoje.plusDays(DIAS_PROXIMA))) return SituacaoVacina.FUTURA;
        if (p.data().isAfter(hoje)) return SituacaoVacina.PROXIMA;
        return p.data().plusDays(DIAS_TOLERANCIA).isBefore(hoje) ? SituacaoVacina.ATRASADA : SituacaoVacina.TOMAR_AGORA;
    }

    private boolean prazoEncerrado(Dose d) {
        LocalDate limite = limite(d);
        return limite != null && (hoje.isAfter(limite) || previsoes.get(d.id()).data().isAfter(limite));
    }

    private VacinaAplicada aplicada(Dose d) {
        VacinaAplicada registrada = registradas.get(d.id());
        return registrada != null ? registrada : gripesDeOutras.get(d.id());
    }

    private LocalDate naIdade(Dose d) {
        return nascimento.plusMonths(d.meses());
    }

    private LocalDate limite(Dose d) {
        return d.mesesLimite() == null ? null : nascimento.plusMonths(d.mesesLimite()).minusDays(1);
    }
}

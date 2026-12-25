package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.RotaConfigurada.DataDaViagem;
import com.kowalski.casaapi.passagens.RotaConfigurada.Periodo;

import java.time.Duration;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

final class ViagensDaRota {

    static final Duration VALIDADE_MINIMA = Duration.ofHours(24);
    private static final int VOLTAS_QUE_VALEM = 2;

    private final RotaConfigurada rota;
    private final Set<DataDaViagem> datas;
    private final List<LocalDate> idasFuturas;

    ViagensDaRota(RotaConfigurada rota, LocalDate hoje) {
        this.rota = rota;
        this.datas = new HashSet<>(rota.janela() == null ? rota.datas() : doPeriodo(rota.janela()));
        this.idasFuturas = datas.stream().map(DataDaViagem::ida).filter(ida -> ida.isAfter(hoje)).toList();
    }

    boolean vencida() {
        return idasFuturas.isEmpty();
    }

    Optional<LocalDate> primeiraIda() {
        return idasFuturas.stream().min(LocalDate::compareTo);
    }

    long combinacoes() {
        return (long) idasFuturas.size() * rota.origem().size() * rota.destino().size();
    }

    boolean inclui(Trecho trecho) {
        return rota.origem().contains(trecho.origem()) && rota.destino().contains(trecho.destino())
                && datas.contains(new DataDaViagem(trecho.ida(), trecho.volta()));
    }

    Duration validadeDoPreco(Duration intervalo, int buscasPorRodada) {
        long rodadasPorVolta = Math.ceilDiv(combinacoes(), buscasPorRodada);
        Duration voltas = intervalo.multipliedBy(rodadasPorVolta * VOLTAS_QUE_VALEM);
        return voltas.compareTo(VALIDADE_MINIMA) > 0 ? voltas : VALIDADE_MINIMA;
    }

    private static Collection<DataDaViagem> doPeriodo(Periodo periodo) {
        List<Integer> diasSemana = periodo.diasSemana();
        return periodo.inicio().datesUntil(periodo.fim().plusDays(1))
                .filter(ida -> periodo.inicio().until(ida, ChronoUnit.DAYS) % periodo.passoDias() == 0)
                .filter(ida -> diasSemana == null || diasSemana.isEmpty() || diasSemana.contains(ida.getDayOfWeek().getValue() - 1))
                .flatMap(ida -> comAsVoltas(ida, periodo.duracao()))
                .toList();
    }

    private static Stream<DataDaViagem> comAsVoltas(LocalDate ida, List<Integer> duracao) {
        if (duracao == null || duracao.isEmpty()) return Stream.of(new DataDaViagem(ida, null));
        return IntStream.rangeClosed(duracao.getFirst(), duracao.getLast())
                .mapToObj(dias -> new DataDaViagem(ida, ida.plusDays(dias)));
    }
}

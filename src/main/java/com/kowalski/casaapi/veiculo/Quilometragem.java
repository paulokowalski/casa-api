package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.Regra;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static java.time.temporal.ChronoUnit.DAYS;

record Quilometragem(List<RegistroDeQuilometragem> registros) {

    private static final int DIAS_MINIMOS_PARA_A_MEDIA = 30;
    private static final int DIAS_DA_MEDIA = 365;
    private static final Locale BRASIL = Locale.of("pt", "BR");

    static String emTexto(int km) {
        return String.format(BRASIL, "%,d km", km);
    }

    Optional<RegistroDeQuilometragem> ultimo() {
        return registros.isEmpty() ? Optional.empty() : Optional.of(registros.getLast());
    }

    Optional<Double> kmPorDia() {
        return ultimo().filter(ultimo -> ultimo.getData() != null)
                .flatMap(ultimo -> referenciaDaMedia(ultimo.getData())
                        .map(antes -> (double) (ultimo.getKm() - antes.getKm()) / DAYS.between(antes.getData(), ultimo.getData())));
    }

    Optional<LocalDate> previsaoDe(int km) {
        return kmPorDia().filter(porDia -> porDia > 0)
                .flatMap(porDia -> ultimo().map(ultimo ->
                        ultimo.getData().plusDays((long) Math.ceil((km - ultimo.getKm()) / porDia))));
    }

    void exigirQueAvance(int km) {
        ultimo().ifPresent(ultimo -> Regra.exigir(km >= ultimo.getKm(),
                "A quilometragem não pode ser menor que a última registrada (" + emTexto(ultimo.getKm()) + ")"));
    }

    private Optional<RegistroDeQuilometragem> referenciaDaMedia(LocalDate fim) {
        var antigos = registros.stream()
                .filter(r -> r.getData() != null && DAYS.between(r.getData(), fim) >= DIAS_MINIMOS_PARA_A_MEDIA)
                .sorted(Comparator.comparing(RegistroDeQuilometragem::getData))
                .toList();
        return antigos.stream().filter(r -> DAYS.between(r.getData(), fim) <= DIAS_DA_MEDIA).findFirst()
                .or(() -> antigos.isEmpty() ? Optional.empty() : Optional.of(antigos.getLast()));
    }
}

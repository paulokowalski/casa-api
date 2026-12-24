package com.kowalski.casaapi.agenda;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;
import java.util.stream.Stream;

public enum Alerta {
    NENHUM, NA_HORA, UMA_HORA_ANTES, NO_DIA, NA_VESPERA;

    static final LocalTime MANHA = LocalTime.of(8, 0);
    static final LocalTime NOITE = LocalTime.of(19, 0);
    static final LocalTime CEDO_DEMAIS_PARA_AVISAR_DE_MANHA = MANHA.plusHours(1);

    public Optional<Alerta> vigente(LocalDateTime marcadoEm, LocalDate data, LocalTime hora) {
        if (this == NENHUM) return Optional.empty();
        return Stream.of(this, NO_DIA, UMA_HORA_ANTES, NA_HORA)
                .filter(a -> a.momento(data, hora).filter(m -> !m.isBefore(marcadoEm)).isPresent())
                .findFirst();
    }

    public Optional<LocalDateTime> momento(LocalDate data, LocalTime hora) {
        return switch (this) {
            case NENHUM -> Optional.empty();
            case NA_HORA -> Optional.of(data.atTime(hora != null ? hora : MANHA));
            case UMA_HORA_ANTES -> Optional.of(hora != null ? data.atTime(hora).minusHours(1) : data.atTime(MANHA));
            case NO_DIA -> Optional.of(hora != null && hora.isBefore(CEDO_DEMAIS_PARA_AVISAR_DE_MANHA)
                    ? data.atTime(hora).minusHours(1) : data.atTime(MANHA));
            case NA_VESPERA -> Optional.of(data.minusDays(1).atTime(NOITE));
        };
    }
}

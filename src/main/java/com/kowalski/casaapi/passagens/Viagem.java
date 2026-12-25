package com.kowalski.casaapi.passagens;

import java.time.LocalDate;
import java.util.Objects;

record Viagem(String origem, String destino, LocalDate ida, LocalDate volta) {

    boolean mesmoTrecho(Viagem outra) {
        return origem.equals(outra.origem) && destino.equals(outra.destino);
    }

    boolean mesmasDatas(Viagem outra) {
        return ida.equals(outra.ida) && Objects.equals(volta, outra.volta);
    }

    String titulo() {
        return "Viagem " + origem + " → " + destino;
    }
}

package com.kowalski.casaapi.passagens;

import java.time.LocalDate;

public record Trecho(String rota, String origem, String destino, LocalDate ida, LocalDate volta) {

    Par par() {
        return new Par(rota, origem, destino);
    }

    public record Par(String rota, String origem, String destino) {
    }
}

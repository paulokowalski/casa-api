package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.comum.RelogioConfig;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

final class LeituraDoJson {

    static final double MILISSEGUNDOS = 1000.0;

    private LeituraDoJson() {
    }

    static Optional<LocalDateTime> hora(JsonNode epoch) {
        Double segundos = decimal(epoch);
        if (segundos == null || segundos <= 0) return Optional.empty();
        return Optional.of(LocalDateTime.ofInstant(Instant.ofEpochMilli(Math.round(segundos * MILISSEGUNDOS)), RelogioConfig.FUSO_DA_CASA));
    }

    static String texto(JsonNode n) {
        return n.isString() ? n.stringValue() : null;
    }

    static long inteiro(JsonNode n) {
        return n.isNumber() ? n.asLong() : 0;
    }

    static Double decimal(JsonNode n) {
        return n.isNumber() ? n.asDouble() : null;
    }
}

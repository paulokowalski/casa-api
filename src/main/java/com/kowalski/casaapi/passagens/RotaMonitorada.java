package com.kowalski.casaapi.passagens;

import java.time.OffsetDateTime;
import java.util.Map;

public record RotaMonitorada(RotaConfigurada configuracao, Map<String, Object> json, OffsetDateTime precosDesde,
                             OffsetDateTime atualizadoEm) {
}

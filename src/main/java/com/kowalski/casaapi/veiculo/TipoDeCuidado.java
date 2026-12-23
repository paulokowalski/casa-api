package com.kowalski.casaapi.veiculo;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TipoDeCuidado {
    IPVA("IPVA"),
    LICENCIAMENTO("Licenciamento"),
    SEGURO("Seguro"),
    REVISAO("Revisão"),
    OUTRO("Outro");

    private final String rotulo;
}

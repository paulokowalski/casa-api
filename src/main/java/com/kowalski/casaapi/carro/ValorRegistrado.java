package com.kowalski.casaapi.carro;

import java.math.BigDecimal;

public record ValorRegistrado(String codigoVeiculo, String anoModelo, String ano, String mesReferencia, BigDecimal valor) {

    public boolean doCarro(String codigoFipe, String anoModeloDoCarro, int anoDoCarro) {
        if (!codigoVeiculo.equals(codigoFipe)) return false;
        if (anoModelo != null) return anoModelo.equals(anoModeloDoCarro);
        return String.valueOf(anoDoCarro).equals(ano);
    }
}

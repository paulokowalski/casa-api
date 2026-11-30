package com.kowalski.casaapi.carro;

import java.math.BigDecimal;
import java.util.Objects;

public record ValorFipeDoMes(String codigoVeiculo, String anoModelo, String mesReferencia, String combustivel, String marca,
                             String modelo, String ano, BigDecimal valor) {

    public ValorFipeDoMes {
        Objects.requireNonNull(codigoVeiculo, "codigoVeiculo");
        Objects.requireNonNull(mesReferencia, "mesReferencia");
        Objects.requireNonNull(valor, "valor");
        if (anoModelo == null || !anoModelo.matches("\\d{4,5}-\\d{1,2}")) {
            throw new IllegalArgumentException("Ano-modelo fora do formato da FIPE: " + anoModelo);
        }
        if (!mesReferencia.matches("(0[1-9]|1[0-2])/\\d{4}")) {
            throw new IllegalArgumentException("Mês de referência fora do formato MM/AAAA: " + mesReferencia);
        }
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("Valor FIPE precisa ser maior que zero");
        }
    }
}

package com.kowalski.casaapi.comum;

public class FipeIndisponivelException extends RuntimeException {

    public FipeIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

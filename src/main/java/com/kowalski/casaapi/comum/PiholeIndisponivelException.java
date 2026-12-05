package com.kowalski.casaapi.comum;

public class PiholeIndisponivelException extends RuntimeException {

    public PiholeIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

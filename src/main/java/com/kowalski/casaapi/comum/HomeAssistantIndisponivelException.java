package com.kowalski.casaapi.comum;

public class HomeAssistantIndisponivelException extends RuntimeException {

    public HomeAssistantIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

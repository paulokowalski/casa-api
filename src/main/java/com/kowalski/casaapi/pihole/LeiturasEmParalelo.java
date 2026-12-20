package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.comum.ServicoIndisponivelException;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

final class LeiturasEmParalelo {

    private LeiturasEmParalelo() {
    }

    static <T> Future<T> iniciar(ExecutorService paralelo, Callable<T> leitura) {
        return paralelo.submit(leitura);
    }

    static <T> T esperar(Future<T> leitura) {
        try {
            return leitura.get();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException erro) throw erro;
            throw new ServicoIndisponivelException("Pi-hole indisponível no momento", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicoIndisponivelException("Leitura do Pi-hole interrompida", e);
        }
    }
}

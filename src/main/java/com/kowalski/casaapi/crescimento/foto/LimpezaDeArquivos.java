package com.kowalski.casaapi.crescimento.foto;

import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

@Slf4j
final class LimpezaDeArquivos {

    private final FotoStorage storage;

    LimpezaDeArquivos(FotoStorage storage) {
        this.storage = storage;
    }

    void apagarSeDesfizer(String chave) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) apagarArquivos(chave);
            }
        });
    }

    void apagarDepoisDeConfirmar(List<String> chaves) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            chaves.forEach(this::apagarArquivos);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                chaves.forEach(LimpezaDeArquivos.this::apagarArquivos);
            }
        });
    }

    void apagarArquivos(String chave) {
        for (Variante v : Variante.values()) {
            try {
                storage.apagar(chave + v.sufixo());
            } catch (RuntimeException e) {
                log.warn("Não apaguei {}{}: {}", chave, v.sufixo(), e.getMessage());
            }
        }
    }
}

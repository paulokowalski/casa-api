package com.kowalski.casaapi.config.monitor;

import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;

import java.util.function.Supplier;

/** Cria as tabelas de um serviço no banco do monitoramento uma vez só e troca a falha do banco por 503. */
@Slf4j
public final class TabelasDoMonitor {

    private static final String INDISPONIVEL = "O banco do monitoramento (MariaDB) está indisponível";

    private final String servico;
    private final Runnable criar;
    private volatile boolean prontas;

    public TabelasDoMonitor(String servico, Runnable criar) {
        this.servico = servico;
        this.criar = criar;
    }

    public boolean preparar() {
        if (prontas) return true;
        synchronized (this) {
            if (prontas) return true;
            try {
                criar.run();
                prontas = true;
                log.info("Monitoramento: tabelas prontas ({})", servico);
            } catch (DataAccessException e) {
                log.warn("Monitoramento: MariaDB indisponível ({}): {}", servico, e.getMostSpecificCause().getMessage());
            }
            return prontas;
        }
    }

    public void executar(Runnable comando) {
        consultar(() -> {
            comando.run();
            return true;
        });
    }

    public <T> T consultar(Supplier<T> consulta) {
        if (!preparar()) throw new ServicoIndisponivelException(INDISPONIVEL, null);
        try {
            return consulta.get();
        } catch (DataAccessException e) {
            throw new ServicoIndisponivelException(INDISPONIVEL, e);
        }
    }
}

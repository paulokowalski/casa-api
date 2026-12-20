package com.kowalski.casaapi.config.monitor;

import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TabelasDoMonitorTest {

    final AtomicInteger tentativas = new AtomicInteger();

    /** Criação de tabelas que falha nas primeiras {@code falhas} tentativas e depois funciona. */
    TabelasDoMonitor falhandoAs(int falhas) {
        return new TabelasDoMonitor("teste", () -> {
            if (tentativas.incrementAndGet() <= falhas) throw new DataAccessResourceFailureException("banco fora");
        });
    }

    @Test
    void tentaDeNovoDepoisDeFalharESoCriaUmaVezQuandoDaCerto() {
        TabelasDoMonitor tabelas = falhandoAs(1);

        assertThat(tabelas.preparar()).isFalse();
        assertThat(tabelas.preparar()).isTrue();
        assertThat(tabelas.preparar()).isTrue();
        assertThat(tentativas).hasValue(2);
    }

    @Test
    void consultaComOBancoForaDa503SemRodarAConsulta() {
        TabelasDoMonitor tabelas = falhandoAs(1);
        AtomicInteger consultas = new AtomicInteger();

        assertThatThrownBy(() -> tabelas.consultar(consultas::incrementAndGet))
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("O banco do monitoramento (MariaDB) está indisponível");
        assertThat(consultas).hasValue(0);
    }

    @Test
    void erroDoBancoNaConsultaViraServicoIndisponivel() {
        TabelasDoMonitor tabelas = falhandoAs(0);
        var erro = new DataAccessResourceFailureException("caiu no meio");

        assertThatThrownBy(() -> tabelas.consultar(() -> { throw erro; }))
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasCause(erro);
    }

    @Test
    void comandoRodaComAsTabelasProntas() {
        AtomicInteger gravacoes = new AtomicInteger();

        falhandoAs(0).executar(gravacoes::incrementAndGet);

        assertThat(gravacoes).hasValue(1);
    }

    @Test
    void comandoComOBancoForaDa503SemRodar() {
        AtomicInteger gravacoes = new AtomicInteger();

        assertThatThrownBy(() -> falhandoAs(1).executar(gravacoes::incrementAndGet))
                .isInstanceOf(ServicoIndisponivelException.class);
        assertThat(gravacoes).hasValue(0);
    }

    @Test
    void erroDoBancoNoComandoViraServicoIndisponivel() {
        var erro = new DataAccessResourceFailureException("caiu no meio");

        assertThatThrownBy(() -> falhandoAs(0).executar(() -> { throw erro; }))
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasCause(erro);
    }

    @Test
    void consultaComAsTabelasProntasDevolveOResultado() {
        assertThat(falhandoAs(0).consultar(() -> 42)).isEqualTo(42);
    }
}

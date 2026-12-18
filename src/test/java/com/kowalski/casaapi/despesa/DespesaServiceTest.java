package com.kowalski.casaapi.despesa;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class DespesaServiceTest {

    private final DespesaRepository repository = mock(DespesaRepository.class);
    private final DespesaService service = new DespesaService(repository);

    private static TotaisDoMes mes(int mes, String valor) {
        return new TotaisDoMes(mes, new BigDecimal(valor), BigDecimal.ZERO, new BigDecimal(valor));
    }

    @Test
    void anualTrazSoOsMesesQueOBancoDevolveComAChaveComDoisDigitos() {
        when(repository.totaisPorMes("ANA", 2026)).thenReturn(List.of(mes(2, "2"), mes(10, "10")));

        DespesaAnualResponse r = service.buscarDespesasAnuais("2026", "ana");

        assertThat(r.pessoa()).isEqualTo("ANA");
        assertThat(r.ano()).isEqualTo("2026");
        assertThat(r.despesasPorMes().keySet()).containsExactly("02", "10");
        assertThat(r.despesasPorMes().get("10").valorMes()).isEqualByComparingTo("10");
        assertThat(r.despesasPorMes().get("10").gastosNoCartao()).isEqualByComparingTo("10");
        verify(repository, times(1)).totaisPorMes("ANA", 2026);
    }

    @Test
    void anoSemComprasVoltaSemNenhumMes() {
        when(repository.totaisPorMes("ANA", 2030)).thenReturn(List.of());

        assertThat(service.buscarDespesasAnuais("2030", "ANA").despesasPorMes()).isEmpty();
    }

    @Test
    void validaOsParametros() {
        assertThatThrownBy(() -> service.buscarDespesasAnuais("", "ANA")).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.buscarDespesasAnuais("2026", " ")).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.buscarDespesasAnuais("26", "ANA")).isInstanceOf(RegraDeNegocioException.class);
        verifyNoInteractions(repository);
    }
}

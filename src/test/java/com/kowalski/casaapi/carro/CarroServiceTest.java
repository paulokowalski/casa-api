package com.kowalski.casaapi.carro;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CarroServiceTest {

    private static final BigDecimal VALOR = new BigDecimal("85000.00");

    final CarroRepository repositorio = mock(CarroRepository.class);
    final CarroService service = new CarroService(repositorio);

    static ValorFipeDoMes valor(String anoModelo, String mes, BigDecimal valor) {
        return new ValorFipeDoMes("001234-5", anoModelo, mes, "Gasolina", "Marca", "Modelo 1.0", "2022", valor);
    }

    @Test
    void valorValidoDaFipe() {
        ValorFipeDoMes v = valor("2022-1", "12/2026", VALOR);

        assertThat(v.anoModelo()).isEqualTo("2022-1");
        assertThat(valor("32000-1", "01/2026", VALOR).anoModelo()).isEqualTo("32000-1");
        assertThat(valor("2022-12", "10/2026", VALOR).mesReferencia()).isEqualTo("10/2026");
    }

    @Test
    void anoModeloForaDoFormatoEhRecusado() {
        for (String ano : new String[]{null, "", "2022", "22-1", "2022-", "2022-123", "2022/1", "abcd-1"})
            assertThatThrownBy(() -> valor(ano, "12/2026", VALOR))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("Ano-modelo fora do formato da FIPE");
    }

    @Test
    void mesDeReferenciaPrecisaSerMMAAAA() {
        for (String mes : new String[]{"13/2026", "00/2026", "1/2026", "12/26", "2026/12", "dezembro/2026", "12-2026"})
            assertThatThrownBy(() -> valor("2022-1", mes, VALOR))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("Mês de referência fora do formato MM/AAAA");
    }

    @Test
    void valorPrecisaSerMaiorQueZero() {
        assertThatThrownBy(() -> valor("2022-1", "12/2026", BigDecimal.ZERO)).hasMessage("Valor FIPE precisa ser maior que zero");
        assertThatThrownBy(() -> valor("2022-1", "12/2026", new BigDecimal("-1"))).hasMessage("Valor FIPE precisa ser maior que zero");
    }

    @Test
    void camposObrigatorios() {
        assertThatThrownBy(() -> new ValorFipeDoMes(null, "2022-1", "12/2026", null, null, null, null, VALOR))
                .isInstanceOf(NullPointerException.class).hasMessage("codigoVeiculo");
        assertThatThrownBy(() -> new ValorFipeDoMes("001234-5", "2022-1", null, null, null, null, null, VALOR))
                .isInstanceOf(NullPointerException.class).hasMessage("mesReferencia");
        assertThatThrownBy(() -> new ValorFipeDoMes("001234-5", "2022-1", "12/2026", null, null, null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("valor");
    }

    @Test
    void registrarDizSeOValorEraNovo() {
        ValorFipeDoMes v = valor("2022-1", "12/2026", VALOR);
        when(repositorio.registrarSeNovo("001234-5", "2022-1", "12/2026", "Gasolina", "Marca", "Modelo 1.0", "2022", VALOR))
                .thenReturn(1, 0);

        assertThat(service.registrar(v)).isTrue();
        assertThat(service.registrar(v)).isFalse();
    }

    @Test
    void historicoSemCodigosNaoConsultaOBanco() {
        assertThat(service.historicoDos(List.of())).isEmpty();
        verify(repositorio, never()).historicoDosVeiculos(any());
    }
}

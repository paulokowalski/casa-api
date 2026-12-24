package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RetornoDoSolarServiceTest {

    static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-23T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);

    final SistemaSolarRepository repositorio = mock(SistemaSolarRepository.class);
    final GeracaoService geracao = mock(GeracaoService.class);
    final TarifaEnergiaService tarifas = mock(TarifaEnergiaService.class);
    final RetornoDoSolarService service = new RetornoDoSolarService(repositorio, geracao, tarifas, RELOGIO);

    @Test
    void semCadastroDevolveVazio() {
        assertThat(service.sistema()).isEqualTo(new Sistema(null, null));
    }

    @Test
    void salvarCriaALinhaUnica() {
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        Sistema salvo = service.salvar(new Sistema(new BigDecimal("25000"), LocalDate.of(2025, 11, 10)));

        assertThat(salvo.custo()).isEqualByComparingTo("25000");
        assertThat(salvo.instaladoEm()).isEqualTo(LocalDate.of(2025, 11, 10));
        verify(repositorio).save(any(SistemaSolar.class));
    }

    @Test
    void salvarAtualizaALinhaQueJaExiste() {
        SistemaSolar existente = SistemaSolar.novo();
        existente.definir(BigDecimal.TEN, null, LocalDate.of(2026, 12, 23));
        when(repositorio.findById(SistemaSolar.ID)).thenReturn(Optional.of(existente));
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        service.salvar(new Sistema(new BigDecimal("30000"), null));

        assertThat(existente.getCusto()).isEqualByComparingTo("30000");
    }

    @Test
    void corpoVazioApaga() {
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThat(service.salvar(null)).isEqualTo(new Sistema(null, null));
    }

    static List<GeracaoMesAnoResponse> ano(int ano, double kwh) {
        return List.of(new GeracaoMesAnoResponse(Month.JANUARY, Year.of(ano), kwh), new GeracaoMesAnoResponse(Month.DECEMBER, Year.of(ano), kwh));
    }

    @Test
    void retornoJuntaOsAnosDesdeAInstalacaoComATarifaDoUsuario() {
        SistemaSolar sistema = SistemaSolar.novo();
        sistema.definir(new BigDecimal("1000"), LocalDate.of(2025, 1, 10), LocalDate.of(2026, 12, 23));
        when(repositorio.findById(SistemaSolar.ID)).thenReturn(Optional.of(sistema));
        when(tarifas.doUsuario()).thenReturn(new TarifaEnergiaService.TarifaEnergia(new BigDecimal("2")));
        when(geracao.doAno(2025)).thenReturn(ano(2025, 100));
        when(geracao.doAno(2026)).thenReturn(ano(2026, 50));

        var r = service.retorno(2026, 12);

        assertThat(r.desde()).isEqualTo(YearMonth.of(2025, 1));
        assertThat(r.kwhDoMes()).isEqualTo(50);
        assertThat(r.kwhDoMesNoAnoPassado()).isEqualTo(100);
        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(300);
        assertThat(r.economiaDesdeAInstalacao()).isEqualByComparingTo("600.00");
        verify(geracao, never()).doAno(2024);
    }

    @Test
    void semDataDaInstalacaoVoltaAteUmAnoSemGeracao() {
        when(tarifas.doUsuario()).thenReturn(new TarifaEnergiaService.TarifaEnergia(null));
        when(geracao.doAno(2026)).thenReturn(ano(2026, 50));
        when(geracao.doAno(2025)).thenReturn(ano(2025, 100));
        when(geracao.doAno(2024)).thenReturn(List.of());

        var r = service.retorno(2026, 12);

        assertThat(r.desde()).isEqualTo(YearMonth.of(2025, 1));
        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(300);
        assertThat(r.economiaDoMes()).isNull();
        verify(geracao, never()).doAno(2023);
    }

    @Test
    void semDataVoltaNoMaximo10Anos() {
        when(tarifas.doUsuario()).thenReturn(new TarifaEnergiaService.TarifaEnergia(null));
        for (int a = 2010; a <= 2026; a++) when(geracao.doAno(a)).thenReturn(ano(a, 1));

        service.retorno(2026, 12);

        verify(geracao).doAno(2017);
        verify(geracao, never()).doAno(2016);
    }

    @Test
    void mesEscolhidoDeAnosAtrasTambemBuscaOAnoDeleEOAnterior() {
        SistemaSolar sistema = SistemaSolar.novo();
        sistema.definir(null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 23));
        when(repositorio.findById(SistemaSolar.ID)).thenReturn(Optional.of(sistema));
        when(tarifas.doUsuario()).thenReturn(new TarifaEnergiaService.TarifaEnergia(null));
        when(geracao.doAno(2023)).thenReturn(ano(2023, 7));
        when(geracao.doAno(2022)).thenReturn(ano(2022, 3));

        var r = service.retorno(2023, 1);

        assertThat(r.kwhDoMes()).isEqualTo(7);
        assertThat(r.kwhDoMesNoAnoPassado()).isEqualTo(3);
    }

    @Test
    void semDataEmJaneiroSemLeituraAindaOlhaOsAnosAnteriores() {
        Clock primeiroDeJaneiro = Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), RelogioConfig.FUSO_DA_CASA);
        var emJaneiro = new RetornoDoSolarService(repositorio, geracao, tarifas, primeiroDeJaneiro);
        when(tarifas.doUsuario()).thenReturn(new TarifaEnergiaService.TarifaEnergia(null));
        when(geracao.doAno(2027)).thenReturn(List.of());
        when(geracao.doAno(2026)).thenReturn(ano(2026, 50));
        when(geracao.doAno(2025)).thenReturn(ano(2025, 100));

        var r = emJaneiro.retorno(2027, 1);

        assertThat(r.desde()).isEqualTo(YearMonth.of(2025, 1));
        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(300);
    }

    @Test
    void semDataUmAnoVazioNoMeioNaoMudaODesdeConformeOMesEscolhido() {
        when(tarifas.doUsuario()).thenReturn(new TarifaEnergiaService.TarifaEnergia(null));
        when(geracao.doAno(2026)).thenReturn(ano(2026, 50));
        when(geracao.doAno(2025)).thenReturn(List.of());
        when(geracao.doAno(2024)).thenReturn(ano(2024, 100));

        var r = service.retorno(2025, 1);

        assertThat(r.desde()).isEqualTo(YearMonth.of(2026, 1));
        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(100);
        assertThat(r.kwhDoMesNoAnoPassado()).isEqualTo(100);
    }
}

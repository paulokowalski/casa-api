package com.kowalski.casaapi.renda;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.pessoa.PessoaService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RendaServiceTest {

    private static final LocalDate NOV = LocalDate.of(2026, 11, 1);

    private final PessoaService pessoaService = mock(PessoaService.class);
    private final RendaMensalRepository rendaRepository = mock(RendaMensalRepository.class);
    private final RendaService renda = new RendaService(rendaRepository, pessoaService);

    @Test
    void rendaDoProprioMesNaoEHerdada() {
        when(rendaRepository.findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(1L, NOV))
                .thenReturn(Optional.of(new RendaMensal(new RendaMensal.Id(1L, NOV), new BigDecimal("5000.00"))));

        assertThat(renda.obter(1L, NOV))
                .isEqualTo(new RendaResponse("2026-11", new BigDecimal("5000.00"), "2026-11", false, false));
    }

    @Test
    void mesSemRendaHerdaAMaisRecente() {
        var setembro = LocalDate.of(2026, 9, 1);
        when(rendaRepository.findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(1L, NOV))
                .thenReturn(Optional.of(new RendaMensal(new RendaMensal.Id(1L, setembro), new BigDecimal("4000.00"))));

        assertThat(renda.obter(1L, NOV))
                .isEqualTo(new RendaResponse("2026-11", new BigDecimal("4000.00"), "2026-09", true, false));
    }

    @Test
    void semNenhumaRendaVoltaVazio() {
        assertThat(renda.obter(1L, NOV)).isEqualTo(new RendaResponse("2026-11", null, null, false, false));
    }

    @Test
    void valorZeradoOuNuloGravaQueOMesNaoTemValorProprio() {
        renda.salvar(1L, NOV, new RendaInput(BigDecimal.ZERO));
        renda.salvar(1L, NOV, new RendaInput(null));
        renda.salvar(1L, NOV, null);

        verify(rendaRepository, times(3)).save(argThat(r -> r.getValor().signum() == 0
                && r.getId().equals(new RendaMensal.Id(1L, NOV))));
        verify(rendaRepository, never()).deleteById(any());
    }

    @Test
    void rendaRemovidaNaoVoltaAHerdarOMesAnterior() {
        when(rendaRepository.findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(1L, NOV))
                .thenReturn(Optional.of(new RendaMensal(new RendaMensal.Id(1L, NOV), BigDecimal.ZERO)));

        assertThat(renda.obter(1L, NOV)).isEqualTo(new RendaResponse("2026-11", null, null, false, false));
    }

    @Test
    void semValorProprioUsaARendaDoCadastro() {
        when(pessoaService.rendaDoCadastro(1L)).thenReturn(Optional.of(new BigDecimal("7000.00")));

        assertThat(renda.obter(1L, NOV))
                .isEqualTo(new RendaResponse("2026-11", new BigDecimal("7000.00"), null, false, true));
    }

    @Test
    void valorDoMesTemPrioridadeSobreOCadastro() {
        when(pessoaService.rendaDoCadastro(1L)).thenReturn(Optional.of(new BigDecimal("7000.00")));
        when(rendaRepository.findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(1L, NOV))
                .thenReturn(Optional.of(new RendaMensal(new RendaMensal.Id(1L, NOV), new BigDecimal("5000.00"))));

        assertThat(renda.obter(1L, NOV))
                .isEqualTo(new RendaResponse("2026-11", new BigDecimal("5000.00"), "2026-11", false, false));
    }

    @Test
    void valorRemovidoNoMesVoltaAUsarOCadastro() {
        var setembro = LocalDate.of(2026, 9, 1);
        when(pessoaService.rendaDoCadastro(1L)).thenReturn(Optional.of(new BigDecimal("7000.00")));
        when(rendaRepository.findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(1L, NOV))
                .thenReturn(Optional.of(new RendaMensal(new RendaMensal.Id(1L, setembro), BigDecimal.ZERO)));

        assertThat(renda.obter(1L, NOV))
                .isEqualTo(new RendaResponse("2026-11", new BigDecimal("7000.00"), null, false, true));
    }

    @Test
    void mesSeguinteAoDaRemocaoTambemFicaSemRenda() {
        var setembro = LocalDate.of(2026, 9, 1);
        when(rendaRepository.findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(1L, NOV))
                .thenReturn(Optional.of(new RendaMensal(new RendaMensal.Id(1L, setembro), BigDecimal.ZERO)));

        assertThat(renda.obter(1L, NOV)).isEqualTo(new RendaResponse("2026-11", null, null, false, false));
    }

    @Test
    void valorPositivoSalvaARenda() {
        renda.salvar(1L, NOV, new RendaInput(new BigDecimal("10.00")));

        verify(rendaRepository).save(argThat(r -> r.getValor().compareTo(BigDecimal.TEN) == 0
                && r.getId().equals(new RendaMensal.Id(1L, NOV))));
    }

    @Test
    void rendaDePessoaInexistenteDa404() {
        doThrow(new RecursoNaoEncontradoException("Pessoa 99 não encontrada")).when(pessoaService).garantirQueExiste(99L);

        assertThatThrownBy(() -> renda.salvar(99L, NOV, new RendaInput(BigDecimal.TEN)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(rendaRepository, never()).save(any());
    }
}

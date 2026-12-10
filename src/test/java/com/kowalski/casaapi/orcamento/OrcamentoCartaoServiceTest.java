package com.kowalski.casaapi.orcamento;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.pessoa.PessoaService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class OrcamentoCartaoServiceTest {

    private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
    private static final LocalDate SET = LocalDate.of(2026, 9, 1);

    private final PessoaService pessoaService = mock(PessoaService.class);
    private final OrcamentoCartaoMensalRepository repository = mock(OrcamentoCartaoMensalRepository.class);
    private final OrcamentoCartaoService orcamento = new OrcamentoCartaoService(repository, pessoaService);

    private void ultimoValor(LocalDate mes, String valor) {
        when(repository.findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(1L, NOV))
                .thenReturn(Optional.of(new OrcamentoCartaoMensal(new OrcamentoCartaoMensal.Id(1L, mes), new BigDecimal(valor))));
    }

    private void cadastro(String valor) {
        when(pessoaService.orcamentoCartaoDoCadastro(1L)).thenReturn(Optional.of(new BigDecimal(valor)));
    }

    @Test
    void valorDoProprioMesNaoEHerdado() {
        cadastro("9000.00");
        ultimoValor(NOV, "3000.00");

        assertThat(orcamento.obter(1L, NOV))
                .usingRecursiveComparison().withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new OrcamentoCartaoResponse("2026-11", new BigDecimal("3000.00"), "2026-11", false, false));
    }

    @Test
    void mesSemValorHerdaOMaisRecente() {
        ultimoValor(SET, "2500.00");

        assertThat(orcamento.obter(1L, NOV))
                .usingRecursiveComparison().withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new OrcamentoCartaoResponse("2026-11", new BigDecimal("2500.00"), "2026-09", true, false));
    }

    @Test
    void semValorProprioUsaOOrcamentoDoCadastro() {
        cadastro("4000.00");

        assertThat(orcamento.obter(1L, NOV))
                .usingRecursiveComparison().withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new OrcamentoCartaoResponse("2026-11", new BigDecimal("4000.00"), null, false, true));
    }

    @Test
    void valorRemovidoVoltaAUsarOCadastro() {
        cadastro("4000.00");
        ultimoValor(SET, "0");

        assertThat(orcamento.obter(1L, NOV))
                .usingRecursiveComparison().withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new OrcamentoCartaoResponse("2026-11", new BigDecimal("4000.00"), null, false, true));
    }

    @Test
    void semNadaVoltaVazio() {
        ultimoValor(SET, "0");

        assertThat(orcamento.obter(1L, NOV)).isEqualTo(new OrcamentoCartaoResponse("2026-11", null, null, false, false));
    }

    @Test
    void valorZeradoOuNuloGravaQueOMesNaoTemValorProprio() {
        orcamento.salvar(1L, NOV, new OrcamentoCartaoInput(BigDecimal.ZERO));
        orcamento.salvar(1L, NOV, new OrcamentoCartaoInput(null));
        orcamento.salvar(1L, NOV, null);

        verify(repository, times(3)).save(argThat(o -> o.getValor().signum() == 0
                && o.getId().equals(new OrcamentoCartaoMensal.Id(1L, NOV))));
    }

    @Test
    void valorPositivoSalvaOOrcamentoDoMes() {
        orcamento.salvar(1L, NOV, new OrcamentoCartaoInput(new BigDecimal("3000.00")));

        verify(repository).save(argThat(o -> o.getValor().compareTo(new BigDecimal("3000")) == 0
                && o.getId().equals(new OrcamentoCartaoMensal.Id(1L, NOV))));
    }

    @Test
    void orcamentoDePessoaInexistenteDa404() {
        doThrow(new RecursoNaoEncontradoException("Pessoa 99 não encontrada")).when(pessoaService).garantirQueExiste(99L);

        assertThatThrownBy(() -> orcamento.salvar(99L, NOV, new OrcamentoCartaoInput(BigDecimal.TEN)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(repository, never()).save(any());
    }
}

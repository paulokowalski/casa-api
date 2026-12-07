package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.pessoa.PessoaService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FaturaServiceTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), RelogioConfig.FUSO_DA_CASA);
    private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
    private static final LocalDate DEZ = LocalDate.of(2026, 12, 1);
    private static final LocalDate DIA_10 = LocalDate.of(2026, 11, 10);

    private final PessoaService pessoaService = mock(PessoaService.class);
    private final FaturaPagaRepository faturaRepository = mock(FaturaPagaRepository.class);
    private final FaturaService fatura = new FaturaService(faturaRepository, pessoaService, RELOGIO);

    @Test
    void faturaSemRegistroNaoEstaPaga() {
        assertThat(fatura.obter(1L, NOV)).isEqualTo(new FaturaResponse("2026-11", false, null));
    }

    @Test
    void marcarComoPagaSemDataUsaHoje() {
        var id = new FaturaPaga.Id(1L, NOV);
        when(faturaRepository.findById(id)).thenReturn(Optional.of(new FaturaPaga(id, LocalDate.now(RELOGIO))));

        FaturaResponse r = fatura.salvar(1L, NOV, new FaturaInput(true, null));

        verify(faturaRepository).save(argThat(f -> f.getDataPagamento().equals(LocalDate.now(RELOGIO))));
        assertThat(r).isEqualTo(new FaturaResponse("2026-11", true, LocalDate.of(2026, 11, 23)));
    }

    @Test
    void desmarcarApagaORegistro() {
        fatura.salvar(1L, NOV, new FaturaInput(false, null));

        verify(faturaRepository).deleteById(new FaturaPaga.Id(1L, NOV));
        verify(faturaRepository, never()).save(any());
    }

    @Test
    void faturaDePessoaInexistenteDa404() {
        doThrow(new RecursoNaoEncontradoException("Pessoa 99 não encontrada")).when(pessoaService).garantirQueExiste(99L);

        assertThatThrownBy(() -> fatura.salvar(99L, NOV, new FaturaInput(true, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(faturaRepository, never()).save(any());
    }

    @Test
    void faturaComRegistroEstaPagaComADataGravada() {
        var id = new FaturaPaga.Id(1L, NOV);
        when(faturaRepository.findById(id)).thenReturn(Optional.of(new FaturaPaga(id, DIA_10)));

        assertThat(fatura.obter(1L, NOV)).isEqualTo(new FaturaResponse("2026-11", true, DIA_10));
    }

    @Test
    void consultaBuscaPelaPessoaEPelaCompetencia() {
        fatura.obter(2L, DEZ);

        verify(faturaRepository).findById(new FaturaPaga.Id(2L, DEZ));
    }

    @Test
    void obterSemPessoaEhRecusado() {
        assertThatThrownBy(() -> fatura.obter(null, NOV))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A pessoa é obrigatória");
        verifyNoInteractions(faturaRepository);
    }

    @Test
    void marcarComoPagaComDataGuardaADataInformada() {
        fatura.salvar(1L, NOV, new FaturaInput(true, DIA_10));

        var captor = ArgumentCaptor.forClass(FaturaPaga.class);
        verify(faturaRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(new FaturaPaga.Id(1L, NOV));
        assertThat(captor.getValue().getDataPagamento()).isEqualTo(DIA_10);
    }

    @Test
    void hojeSegueOFusoDaCasaENaoOUtc() {
        var noiteEmSaoPaulo = Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        var service = new FaturaService(faturaRepository, pessoaService, noiteEmSaoPaulo);

        service.salvar(1L, NOV, new FaturaInput(true, null));

        verify(faturaRepository).save(argThat(f -> f.getDataPagamento().equals(LocalDate.of(2026, 11, 30))));
    }

    @Test
    void salvarDevolveASituacaoReconsultada() {
        var id = new FaturaPaga.Id(1L, DEZ);
        when(faturaRepository.findById(id)).thenReturn(Optional.of(new FaturaPaga(id, DIA_10)));

        assertThat(fatura.salvar(1L, DEZ, new FaturaInput(true, DIA_10)))
                .isEqualTo(new FaturaResponse("2026-12", true, DIA_10));
    }

    @Test
    void desmarcarDevolveNaoPaga() {
        assertThat(fatura.salvar(1L, NOV, new FaturaInput(false, DIA_10)))
                .isEqualTo(new FaturaResponse("2026-11", false, null));
        verify(faturaRepository, never()).save(any());
    }

    @Test
    void desmarcarDePessoaInexistenteNaoApagaNada() {
        doThrow(new RecursoNaoEncontradoException("Pessoa 99 não encontrada")).when(pessoaService).garantirQueExiste(99L);

        assertThatThrownBy(() -> fatura.salvar(99L, NOV, new FaturaInput(false, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(faturaRepository, never()).deleteById(any());
    }

    @Test
    void salvarSemPessoaEhRecusado() {
        assertThatThrownBy(() -> fatura.salvar(null, NOV, new FaturaInput(true, DIA_10)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A pessoa é obrigatória");
        verifyNoInteractions(pessoaService, faturaRepository);
    }

    @Test
    void salvarSemCorpoEhRecusado() {
        assertThatThrownBy(() -> fatura.salvar(1L, NOV, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Informe se a fatura está paga");
        verifyNoInteractions(pessoaService, faturaRepository);
    }

    @Test
    void faturaDeJaneiroFormataComMesComDoisDigitos() {
        assertThat(fatura.obter(1L, LocalDate.of(2027, 1, 1)).competencia()).isEqualTo("2027-01");
    }
}

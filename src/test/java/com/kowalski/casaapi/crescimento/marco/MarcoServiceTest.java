package com.kowalski.casaapi.crescimento.marco;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.marco.MarcoDtos.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MarcoServiceTest {

    static Crianca crianca(LocalDate nasc, Double semanas) {
        Crianca c = new Crianca();
        c.setNascimento(nasc);
        if (semanas != null) c.setIdadeGestacionalSemanas(semanas);
        return c;
    }

    @Test
    void catalogoTemIdsUnicosEQuatroMarcosPorFaixa() {
        assertThat(new HashSet<>(CatalogoMarcos.MARCOS.stream().map(CatalogoMarcos.Marco::id).toList())).hasSize(CatalogoMarcos.MARCOS.size());
        for (var f : CatalogoMarcos.FAIXAS) assertThat(CatalogoMarcos.MARCOS.stream().filter(m -> m.faixaId().equals(f.id()))).hasSize(4);
    }

    @Test
    void faseAtualEAtencao() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);
        Crianca c = crianca(hoje.minusMonths(7), 39.0);
        MarcoAtingido m = new MarcoAtingido();
        m.setMarcoId("m03d");
        m.setAtingidoEm(hoje.minusMonths(2));
        MarcosResponse r = MarcoService.montar(c, List.of(m), hoje);
        assertThat(r.faixaAtualId()).isEqualTo("f4");
        assertThat(r.idadeCorrigida()).isFalse();
        assertThat(r.marcosAtencao()).isEqualTo(4 * 4 - 1);
        FaixaResponse f3 = r.faixas().get(3);
        assertThat(f3.atingidos()).isEqualTo(1);
        assertThat(f3.marcos().stream().filter(x -> x.id().equals("m03d")).findFirst().orElseThrow().situacao()).isEqualTo(SituacaoMarco.ATINGIDO);
        assertThat(r.faixas().get(4).marcos()).allMatch(x -> x.situacao() == SituacaoMarco.ESPERADO);
        assertThat(r.faixas().get(5).situacao()).isEqualTo(SituacaoFaixa.PROXIMA);
    }

    @Test
    void prematuroUsaIdadeCorrigida() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);
        MarcosResponse r = MarcoService.montar(crianca(hoje.minusMonths(4), 31.0), List.of(), hoje);
        assertThat(r.idadeCorrigida()).isTrue();
        assertThat(r.idadeDias()).isEqualTo(60);
        assertThat(r.faixaAtualId()).isEqualTo("f1");
        assertThat(MarcoService.montar(crianca(hoje.minusMonths(4), 39.0), List.of(), hoje).faixaAtualId()).isEqualTo("f3");
    }

    static final LocalDate HOJE = LocalDate.of(2026, 11, 23);
    static final LocalDate NASC = LocalDate.of(2026, 5, 1);

    final MarcoAtingidoRepository repositorio = mock(MarcoAtingidoRepository.class);
    final CriancaService criancas = mock(CriancaService.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final Clock relogio = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    final MarcoService service = new MarcoService(repositorio, criancas, acesso, relogio);
    final UUID criancaId = UUID.randomUUID();

    private void prepararGravacao() {
        when(criancas.carregar(criancaId, true)).thenReturn(crianca(NASC, null));
        when(acesso.usuarioId()).thenReturn(7L);
        when(repositorio.findByCriancaIdAndMarcoId(any(), any())).thenReturn(Optional.empty());
    }

    private MarcoAtingido gravado() {
        ArgumentCaptor<MarcoAtingido> salvo = ArgumentCaptor.forClass(MarcoAtingido.class);
        verify(repositorio).save(salvo.capture());
        return salvo.getValue();
    }

    @Test
    void marcarSemDataUsaHojeEMostraAIdade() {
        prepararGravacao();

        MarcoResponse r = service.marcar(criancaId, "m03d", new MarcoInput(null, "  rolou no tapete  "));

        MarcoAtingido m = gravado();
        assertThat(m.getCriancaId()).isEqualTo(criancaId);
        assertThat(m.getMarcoId()).isEqualTo("m03d");
        assertThat(m.getMarcadoPor()).isEqualTo(7L);
        assertThat(m.getAtingidoEm()).isEqualTo(HOJE);
        assertThat(m.getNota()).isEqualTo("rolou no tapete");
        assertThat(m.getAtualizadoEm()).isEqualTo(Instant.parse("2026-11-23T15:00:00Z"));
        assertThat(m.getCriadoEm()).isEqualTo(Instant.parse("2026-11-23T15:00:00Z"));
        assertThat(r.situacao()).isEqualTo(SituacaoMarco.ATINGIDO);
        assertThat(r.idadeAoAtingir()).isEqualTo("6 meses e 22 dias");
    }

    @Test
    void marcarSemDadosUsaHojeESemNota() {
        prepararGravacao();

        service.marcar(criancaId, "m03d", null);

        MarcoAtingido m = gravado();
        assertThat(m.getAtingidoEm()).isEqualTo(HOJE);
        assertThat(m.getNota()).isNull();
    }

    @Test
    void marcarDeNovoAtualizaOMesmoRegistro() {
        prepararGravacao();
        MarcoAtingido existente = new MarcoAtingido();
        existente.setMarcoId("m03d");
        existente.setMarcadoPor(3L);
        existente.setNota("antiga");
        when(repositorio.findByCriancaIdAndMarcoId(criancaId, "m03d")).thenReturn(Optional.of(existente));

        service.marcar(criancaId, "m03d", new MarcoInput(NASC.plusMonths(4), " "));

        assertThat(gravado()).isSameAs(existente);
        assertThat(existente.getAtingidoEm()).isEqualTo(NASC.plusMonths(4));
        assertThat(existente.getNota()).isNull();
        assertThat(existente.getMarcadoPor()).isEqualTo(3L);
    }

    @Test
    void marcarAntesDoNascimentoOuNoFuturoEhRecusado() {
        prepararGravacao();

        assertThatThrownBy(() -> service.marcar(criancaId, "m03d", new MarcoInput(NASC.minusDays(1), null)))
                .hasMessage("A data é anterior ao nascimento");
        assertThatThrownBy(() -> service.marcar(criancaId, "m03d", new MarcoInput(HOJE.plusDays(1), null)))
                .hasMessage("A data não pode ser no futuro");
        verify(repositorio, never()).save(any());
    }

    @Test
    void anotacaoAte500Caracteres() {
        prepararGravacao();

        service.marcar(criancaId, "m03d", new MarcoInput(HOJE, "x".repeat(500)));
        assertThatThrownBy(() -> service.marcar(criancaId, "m03d", new MarcoInput(HOJE, "x".repeat(501))))
                .hasMessage("A anotação pode ter até 500 caracteres");
        verify(repositorio, times(1)).save(any());
    }

    @Test
    void marcoDesconhecidoNaoEhGravado() {
        prepararGravacao();

        assertThatThrownBy(() -> service.marcar(criancaId, "nao-existe", null)).isInstanceOf(NaoEncontradoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    void desmarcarApagaSeExistirENaoReclamaSeNao() {
        prepararGravacao();
        MarcoAtingido m = new MarcoAtingido();
        when(repositorio.findByCriancaIdAndMarcoId(criancaId, "m03d")).thenReturn(Optional.of(m));

        service.desmarcar(criancaId, "m03d");
        service.desmarcar(criancaId, "m03c");

        verify(repositorio).delete(m);
        verify(repositorio, times(1)).delete(any());
        verify(criancas, times(2)).carregar(criancaId, true);
    }
}

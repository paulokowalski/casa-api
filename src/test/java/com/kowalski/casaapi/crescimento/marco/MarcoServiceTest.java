package com.kowalski.casaapi.crescimento.marco;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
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

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MarcoServiceTest {

    static Crianca crianca(LocalDate nasc, Double semanas) {
        Crianca c = nova(Crianca.class);
        com(c, "nascimento", nasc);
        if (semanas != null) com(c, "idadeGestacionalSemanas", semanas);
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
        com(m, "marcoId", "m03d");
        com(m, "atingidoEm", hoje.minusMonths(2));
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
        com(existente, "marcoId", "m03d");
        com(existente, "marcadoPor", 3L);
        com(existente, "nota", "antiga");
        when(repositorio.findByCriancaIdAndMarcoId(criancaId, "m03d")).thenReturn(Optional.of(existente));

        service.marcar(criancaId, "m03d", new MarcoInput(NASC.plusMonths(4), " "));

        assertThat(gravado()).isSameAs(existente);
        assertThat(existente.getAtingidoEm()).isEqualTo(NASC.plusMonths(4));
        assertThat(existente.getNota()).isNull();
        assertThat(existente.getMarcadoPor()).isEqualTo(3L);
    }

    private MarcoAtingido existente(LocalDate atingidoEm) {
        MarcoAtingido existente = new MarcoAtingido();
        com(existente, "marcoId", "m03d");
        com(existente, "atingidoEm", atingidoEm);
        when(repositorio.findByCriancaIdAndMarcoId(criancaId, "m03d")).thenReturn(Optional.of(existente));
        return existente;
    }

    @Test
    void anotarSemDataNumMarcoSemDataContinuaSemData() {
        prepararGravacao();
        MarcoAtingido existente = existente(null);

        MarcoResponse r = service.marcar(criancaId, "m03d", new MarcoInput(null, "rolou cedo"));

        assertThat(gravado()).isSameAs(existente);
        assertThat(existente.getAtingidoEm()).isNull();
        assertThat(existente.getNota()).isEqualTo("rolou cedo");
        assertThat(r.atingidoEm()).isNull();
        assertThat(r.idadeAoAtingir()).isNull();
    }

    @Test
    void anotarSemDataNumMarcoComDataMantemAData() {
        prepararGravacao();
        MarcoAtingido existente = existente(NASC.plusMonths(5));

        MarcoResponse r = service.marcar(criancaId, "m03d", new MarcoInput(null, "rolou cedo"));

        assertThat(existente.getAtingidoEm()).isEqualTo(NASC.plusMonths(5));
        assertThat(r.atingidoEm()).isEqualTo(NASC.plusMonths(5));
        assertThat(r.idadeAoAtingir()).isEqualTo("5 meses");
    }

    @Test
    void informarADataNumMarcoSemDataGravaAData() {
        prepararGravacao();
        MarcoAtingido existente = existente(null);

        service.marcar(criancaId, "m03d", new MarcoInput(NASC.plusMonths(4), null));

        assertThat(existente.getAtingidoEm()).isEqualTo(NASC.plusMonths(4));
    }

    @Test
    void marcarAntesDoNascimentoEhRecusado() {
        prepararGravacao();

        assertThatThrownBy(() -> service.marcar(criancaId, "m03d", new MarcoInput(NASC.minusDays(1), null)))
                .hasMessage("A data é anterior ao nascimento");
        verify(repositorio, never()).save(any());
    }

    @Test
    void marcoDesconhecidoNaoEhGravado() {
        prepararGravacao();

        assertThatThrownBy(() -> service.marcar(criancaId, "nao-existe", null)).isInstanceOf(NaoEncontradoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    void depoisDos3AnosNaoHaFaseAtualETodasJaPassaram() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);
        MarcosResponse r = MarcoService.montar(crianca(hoje.minusYears(4), 39.0), List.of(), hoje);

        assertThat(r.faixaAtualId()).isNull();
        assertThat(r.faixas()).allMatch(f -> f.situacao() == SituacaoFaixa.PASSADA);
        assertThat(r.marcosAtencao()).isEqualTo(CatalogoMarcos.MARCOS.size());
    }

    @Test
    void naUltimaFaseElaAindaEAAtual() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);
        MarcosResponse r = MarcoService.montar(crianca(hoje.minusMonths(35), 39.0), List.of(), hoje);

        assertThat(r.faixaAtualId()).isEqualTo("f10");
    }

    @Test
    void marcoSemDataNaoTemIdadeAoAtingir() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);
        MarcoAtingido m = new MarcoAtingido();
        com(m, "marcoId", "m03d");

        MarcosResponse r = MarcoService.montar(crianca(hoje.minusMonths(7), 39.0), List.of(m), hoje);

        MarcoResponse marco = r.faixas().get(3).marcos().stream().filter(x -> x.id().equals("m03d")).findFirst().orElseThrow();
        assertThat(marco.situacao()).isEqualTo(SituacaoMarco.ATINGIDO);
        assertThat(marco.atingidoEm()).isNull();
        assertThat(marco.idadeAoAtingir()).isNull();
    }

    @Test
    void marcarAFaseInteiraMarcaSemDataSoOsQueFaltam() {
        prepararGravacao();
        MarcoAtingido jaMarcado = new MarcoAtingido();
        com(jaMarcado, "criancaId", criancaId);
        com(jaMarcado, "marcoId", "m03d");
        com(jaMarcado, "atingidoEm", NASC.plusMonths(5));
        when(repositorio.findByCriancaId(criancaId)).thenReturn(List.of(jaMarcado));

        MarcosResponse r = service.marcarFase(criancaId, "f3");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MarcoAtingido>> salvos = ArgumentCaptor.forClass(List.class);
        verify(repositorio).saveAll(salvos.capture());
        assertThat(salvos.getValue()).hasSize(3).allSatisfy(m -> {
            assertThat(m.getCriancaId()).isEqualTo(criancaId);
            assertThat(m.getAtingidoEm()).isNull();
            assertThat(m.getMarcadoPor()).isEqualTo(7L);
            assertThat(m.getAtualizadoEm()).isEqualTo(Instant.parse("2026-11-23T15:00:00Z"));
        });
        assertThat(salvos.getValue()).extracting(MarcoAtingido::getMarcoId).doesNotContain("m03d");
        assertThat(jaMarcado.getAtingidoEm()).isEqualTo(NASC.plusMonths(5));
        FaixaResponse f3 = r.faixas().get(3);
        assertThat(f3.atingidos()).isEqualTo(4);
        assertThat(f3.marcos()).allMatch(m -> m.situacao() == SituacaoMarco.ATINGIDO);
    }

    @Test
    void marcarDeUmaVezAFaseQueNaoPassouERecusado() {
        prepararGravacao();

        assertThatThrownBy(() -> service.marcarFase(criancaId, "f4"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Só dá para marcar de uma vez uma fase que já passou");
        verify(repositorio, never()).saveAll(any());
    }

    @Test
    void faseDesconhecidaNaoMarcaNada() {
        prepararGravacao();

        assertThatThrownBy(() -> service.marcarFase(criancaId, "f99"))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Fase desconhecida: f99");
        verify(repositorio, never()).saveAll(any());
    }

    @SuppressWarnings("unchecked")
    private List<MarcoAtingido> salvosNaFase() {
        ArgumentCaptor<List<MarcoAtingido>> salvos = ArgumentCaptor.forClass(List.class);
        verify(repositorio).saveAll(salvos.capture());
        return salvos.getValue();
    }

    private MarcoAtingido registrado(String marcoId, LocalDate atingidoEm) {
        MarcoAtingido m = new MarcoAtingido();
        com(m, "criancaId", criancaId);
        com(m, "marcoId", marcoId);
        com(m, "atingidoEm", atingidoEm);
        return m;
    }

    @Test
    void marcarAFaseSemNenhumRegistroGravaOsQuatro() {
        prepararGravacao();
        when(repositorio.findByCriancaId(criancaId)).thenReturn(List.of());

        MarcosResponse r = service.marcarFase(criancaId, "f3");

        assertThat(salvosNaFase()).extracting(MarcoAtingido::getMarcoId).containsExactlyInAnyOrder("m03a", "m03b", "m03c", "m03d");
        assertThat(r.faixas().get(3).atingidos()).isEqualTo(4);
    }

    @Test
    void marcarDeNovoAFaseJaMarcadaNaoGravaNemAlteraNada() {
        prepararGravacao();
        List<MarcoAtingido> todos = List.of(registrado("m03a", NASC.plusMonths(4)), registrado("m03b", null),
                registrado("m03c", null), registrado("m03d", NASC.plusMonths(5)));
        when(repositorio.findByCriancaId(criancaId)).thenReturn(todos);

        service.marcarFase(criancaId, "f3");

        assertThat(salvosNaFase()).isEmpty();
        assertThat(todos).extracting(MarcoAtingido::getAtingidoEm)
                .containsExactly(NASC.plusMonths(4), null, null, NASC.plusMonths(5));
        verify(repositorio, never()).save(any());
    }

    @Test
    void depoisDos3AnosDaParaMarcarAUltimaFase() {
        prepararGravacao();
        when(criancas.carregar(criancaId, true)).thenReturn(crianca(HOJE.minusYears(4), 39.0));
        when(repositorio.findByCriancaId(criancaId)).thenReturn(List.of());

        MarcosResponse r = service.marcarFase(criancaId, "f10");

        assertThat(salvosNaFase()).hasSize(4);
        assertThat(r.faixaAtualId()).isNull();
        assertThat(r.faixas().getLast().atingidos()).isEqualTo(4);
    }

    @Test
    void prematuroNaoMarcaAFaseQueSoPassouPelaIdadeReal() {
        prepararGravacao();
        when(criancas.carregar(criancaId, true)).thenReturn(crianca(NASC, 31.0));

        assertThatThrownBy(() -> service.marcarFase(criancaId, "f3"))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(repositorio, never()).saveAll(any());
    }

    @Test
    void marcarDeUmaVezAProximaFaseOuUmaFuturaERecusado() {
        prepararGravacao();

        assertThatThrownBy(() -> service.marcarFase(criancaId, "f5")).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.marcarFase(criancaId, "f7")).isInstanceOf(RegraDeNegocioException.class);
        verify(repositorio, never()).saveAll(any());
    }

    @Test
    void quemNaoPodeEditarNaoMarcaAFase() {
        when(criancas.carregar(criancaId, true)).thenThrow(new SemPermissaoException("Sem permissão"));

        assertThatThrownBy(() -> service.marcarFase(criancaId, "f3")).isInstanceOf(SemPermissaoException.class);
        verify(repositorio, never()).saveAll(any());
        verify(repositorio, never()).findByCriancaId(any());
    }

    @Test
    void aFaseAtualAcabaNoDia1095() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);

        assertThat(MarcoService.montar(crianca(hoje.minusDays(1095), 39.0), List.of(), hoje).faixaAtualId()).isEqualTo("f10");
        assertThat(MarcoService.montar(crianca(hoje.minusDays(1096), 39.0), List.of(), hoje).faixaAtualId()).isNull();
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

package com.kowalski.casaapi.crescimento.vacina;

import com.kowalski.casaapi.crescimento.agenda.AgendaService;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.TipoCompromisso;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.*;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VacinaServiceTest {

    static final LocalDate NASC = LocalDate.of(2026, 5, 1);

    static Crianca crianca() {
        Crianca c = new Crianca();
        c.setNascimento(NASC);
        return c;
    }

    static VacinaAplicada aplicada(String id, LocalDate data) {
        VacinaAplicada v = new VacinaAplicada();
        v.setVacinaId(id);
        v.setAplicadaEm(data);
        return v;
    }

    static Map<String, DoseResponse> doses(VacinasResponse r) {
        return r.grupos().stream().flatMap(g -> g.doses().stream()).collect(Collectors.toMap(DoseResponse::id, Function.identity()));
    }

    @Test
    void idsUnicos() {
        assertThat(new HashSet<>(CatalogoVacinas.DOSES.stream().map(CatalogoVacinas.Dose::id).toList())).hasSize(CatalogoVacinas.DOSES.size());
    }

    @Test
    void situacoes() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);
        VacinasResponse r = VacinaService.montar(crianca(), List.of(aplicada("bcg", NASC), aplicada("hepb", NASC),
                aplicada("rota1", NASC.plusMonths(2)), aplicada("extra-abc", hoje)), hoje);
        Map<String, DoseResponse> d = doses(r);
        assertThat(d.get("bcg").situacao()).isEqualTo(SituacaoVacina.APLICADA);
        assertThat(d.get("penta1").situacao()).isEqualTo(SituacaoVacina.ATRASADA);
        assertThat(d.get("penta3").situacao()).isEqualTo(SituacaoVacina.TOMAR_AGORA);
        assertThat(d.get("covid2").situacao()).isEqualTo(SituacaoVacina.PROXIMA);
        assertThat(d.get("fa1").situacao()).isEqualTo(SituacaoVacina.FUTURA);
        assertThat(d.get("rota2").situacao()).isEqualTo(SituacaoVacina.ATRASADA);
        assertThat(d.get("rota2").dataLimite()).isEqualTo(NASC.plusDays(239));
        assertThat(doses(VacinaService.montar(crianca(), List.of(), NASC.plusDays(240))).get("rota2").situacao())
                .isEqualTo(SituacaoVacina.PRAZO_ENCERRADO);
        assertThat(r.aplicadas()).isEqualTo(3);
        assertThat(r.proximaData()).isEqualTo(NASC.plusMonths(2));
        assertThat(r.extras()).hasSize(1);
        assertThat(r.grupos().get(0).rotulo()).isEqualTo("Ao nascer");
        assertThat(VacinaService.rotulo(48)).isEqualTo("4 anos");
        assertThat(VacinaService.rotulo(15)).isEqualTo("15 meses");
    }

    @Test
    void agendaAgrupaAtrasadasEMostraMesversario() {
        LocalDate hoje = LocalDate.of(2026, 11, 16);
        Crianca c = crianca();
        var doses = VacinaService.montar(c, List.of(), hoje).grupos().stream().flatMap(g -> g.doses().stream()).toList();
        var ag = AgendaService.montar(c, doses, LocalDate.of(2026, 12, 1), hoje);
        assertThat(ag.get(0).tipo()).isEqualTo(TipoCompromisso.VACINA);
        assertThat(ag.get(0).atrasado()).isTrue();
        assertThat(ag.get(0).data()).isEqualTo(NASC);
        assertThat(ag).anyMatch(x -> x.tipo() == TipoCompromisso.CONSULTA && x.dias() == 15);
        assertThat(ag).anyMatch(x -> x.tipo() == TipoCompromisso.MESVERSARIO && x.referencias().equals(List.of("mes-7")));
        assertThat(ag).noneMatch(x -> x.referencias().contains("fa1"));
    }

    static final LocalDate HOJE = LocalDate.of(2026, 11, 23);

    final VacinaAplicadaRepository repositorio = mock(VacinaAplicadaRepository.class);
    final CriancaService criancas = mock(CriancaService.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final Clock relogio = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    final VacinaService service = new VacinaService(repositorio, criancas, acesso, relogio);
    final UUID criancaId = UUID.randomUUID();

    private void prepararGravacao() {
        Crianca c = crianca();
        c.setId(criancaId);
        when(criancas.carregar(criancaId, true)).thenReturn(c);
        when(acesso.usuarioId()).thenReturn(7L);
        when(repositorio.findByCriancaIdAndVacinaId(any(), any())).thenReturn(Optional.empty());
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private VacinaAplicada gravada() {
        ArgumentCaptor<VacinaAplicada> salva = ArgumentCaptor.forClass(VacinaAplicada.class);
        verify(repositorio).save(salva.capture());
        return salva.getValue();
    }

    @Test
    void aplicarSemDataUsaHojeEGuardaQuemRegistrou() {
        prepararGravacao();

        DoseResponse r = service.aplicar(criancaId, "bcg", new VacinaInput(null, "  AB123  ", " "));

        VacinaAplicada v = gravada();
        assertThat(v.getCriancaId()).isEqualTo(criancaId);
        assertThat(v.getVacinaId()).isEqualTo("bcg");
        assertThat(v.getRegistradoPor()).isEqualTo(7L);
        assertThat(v.getAplicadaEm()).isEqualTo(HOJE);
        assertThat(v.getLote()).isEqualTo("AB123");
        assertThat(v.getLocal()).isNull();
        assertThat(v.getAtualizadoEm()).isEqualTo(Instant.parse("2026-11-23T15:00:00Z"));
        assertThat(r.situacao()).isEqualTo(SituacaoVacina.APLICADA);
    }

    @Test
    void aplicarSemDadosUsaHoje() {
        prepararGravacao();

        service.aplicar(criancaId, "bcg", null);

        assertThat(gravada().getAplicadaEm()).isEqualTo(HOJE);
    }

    @Test
    void aplicarDeNovoAtualizaOMesmoRegistro() {
        prepararGravacao();
        VacinaAplicada existente = aplicada("bcg", NASC);
        existente.setRegistradoPor(3L);
        when(repositorio.findByCriancaIdAndVacinaId(criancaId, "bcg")).thenReturn(Optional.of(existente));

        service.aplicar(criancaId, "bcg", new VacinaInput(NASC.plusDays(2), null, null));

        assertThat(gravada()).isSameAs(existente);
        assertThat(existente.getAplicadaEm()).isEqualTo(NASC.plusDays(2));
        assertThat(existente.getRegistradoPor()).isEqualTo(3L);
    }

    @Test
    void aplicarAceitaODiaDoNascimentoEHoje() {
        prepararGravacao();

        service.aplicar(criancaId, "bcg", new VacinaInput(NASC, null, null));
        service.aplicar(criancaId, "hepb", new VacinaInput(HOJE, null, null));

        verify(repositorio, times(2)).save(any());
    }

    @Test
    void aplicarAntesDoNascimentoOuNoFuturoEhRecusado() {
        prepararGravacao();

        assertThatThrownBy(() -> service.aplicar(criancaId, "bcg", new VacinaInput(NASC.minusDays(1), null, null)))
                .hasMessage("A data é anterior ao nascimento");
        assertThatThrownBy(() -> service.aplicar(criancaId, "bcg", new VacinaInput(HOJE.plusDays(1), null, null)))
                .hasMessage("A data não pode ser no futuro");
        verify(repositorio, never()).save(any());
    }

    @Test
    void loteELocalTemTamanhoMaximo() {
        prepararGravacao();

        service.aplicar(criancaId, "bcg", new VacinaInput(HOJE, "x".repeat(40), "y".repeat(80)));
        assertThatThrownBy(() -> service.aplicar(criancaId, "bcg", new VacinaInput(HOJE, "x".repeat(41), null)))
                .hasMessage("O lote pode ter até 40 caracteres");
        assertThatThrownBy(() -> service.aplicar(criancaId, "bcg", new VacinaInput(HOJE, null, "y".repeat(81))))
                .hasMessage("O local pode ter até 80 caracteres");
        verify(repositorio, times(1)).save(any());
    }

    @Test
    void vacinaDesconhecidaNaoEhGravada() {
        prepararGravacao();

        assertThatThrownBy(() -> service.aplicar(criancaId, "nao-existe", null))
                .isInstanceOf(NaoEncontradoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    void quemSoPodeVerNaoAplicaNemRemove() {
        when(criancas.carregar(criancaId, true)).thenThrow(new SemPermissaoException("sem permissão"));

        assertThatThrownBy(() -> service.aplicar(criancaId, "bcg", null)).isInstanceOf(SemPermissaoException.class);
        assertThatThrownBy(() -> service.aplicarExtra(criancaId, new VacinaExtraInput("Gripe", HOJE, null, null)))
                .isInstanceOf(SemPermissaoException.class);
        assertThatThrownBy(() -> service.remover(criancaId, "bcg")).isInstanceOf(SemPermissaoException.class);
        verify(repositorio, never()).save(any());
        verify(repositorio, never()).delete(any());
    }

    @Test
    void extraGanhaIdProprioENomeLimpo() {
        prepararGravacao();

        ExtraResponse r = service.aplicarExtra(criancaId, new VacinaExtraInput("  Meningocócica B  ", HOJE, null, null));

        VacinaAplicada v = gravada();
        assertThat(v.getVacinaId()).matches("extra-[0-9a-f]{10}");
        assertThat(v.getNome()).isEqualTo("Meningocócica B");
        assertThat(r.id()).isEqualTo(v.getVacinaId());
    }

    @Test
    void extraPrecisaDeNomeAte80Caracteres() {
        prepararGravacao();

        assertThatThrownBy(() -> service.aplicarExtra(criancaId, null)).hasMessage("Informe a vacina");
        assertThatThrownBy(() -> service.aplicarExtra(criancaId, new VacinaExtraInput("  ", HOJE, null, null)))
                .hasMessage("Informe o nome da vacina");
        assertThatThrownBy(() -> service.aplicarExtra(criancaId, new VacinaExtraInput("x".repeat(81), HOJE, null, null)))
                .hasMessage("O nome da vacina pode ter até 80 caracteres");
        assertThatThrownBy(() -> service.aplicarExtra(criancaId, new VacinaExtraInput("Gripe", HOJE.plusDays(1), null, null)))
                .hasMessage("A data não pode ser no futuro");
        verify(repositorio, never()).save(any());
    }

    @Test
    void removerApagaARegistrada() {
        prepararGravacao();
        VacinaAplicada v = aplicada("bcg", NASC);
        when(repositorio.findByCriancaIdAndVacinaId(criancaId, "bcg")).thenReturn(Optional.of(v));

        service.remover(criancaId, "bcg");

        verify(repositorio).delete(v);
    }

    @Test
    void removerVacinaNaoRegistradaAvisa() {
        prepararGravacao();

        assertThatThrownBy(() -> service.remover(criancaId, "bcg"))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Esta vacina não está registrada");
        verify(repositorio, never()).delete(any());
    }
}

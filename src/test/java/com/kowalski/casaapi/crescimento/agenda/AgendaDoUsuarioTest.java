package com.kowalski.casaapi.crescimento.agenda;

import com.kowalski.casaapi.crescimento.agenda.AgendaService.Compromisso;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.CompromissoDaCrianca;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.TipoCompromisso;
import com.kowalski.casaapi.crescimento.consulta.ConsultaMarcada;
import com.kowalski.casaapi.crescimento.consulta.ConsultaMarcadaRepository;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.FamiliaService;
import com.kowalski.casaapi.crescimento.vacina.VacinaAplicadaRepository;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.DoseResponse;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.SituacaoVacina;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class AgendaDoUsuarioTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    static final LocalDate DE = LocalDate.of(2026, 12, 1);
    static final LocalDate ATE = LocalDate.of(2026, 12, 31);

    static Crianca crianca(String nome, LocalDate nascimento) {
        Crianca c = nova(Crianca.class);
        com(c, "id", UUID.randomUUID());
        com(c, "nome", nome);
        com(c, "nascimento", nascimento);
        return c;
    }

    static DoseResponse dose(String vacina, LocalDate prevista, SituacaoVacina situacao) {
        return new DoseResponse(UUID.randomUUID().toString(), vacina, "1ª dose", 6, prevista, null, situacao, null, null, null, null, false);
    }

    static ConsultaMarcada consulta(LocalDate data, LocalTime hora, UUID origemId) {
        ConsultaMarcada m = ConsultaMarcada.nova(UUID.randomUUID(), origemId, 7L, Instant.EPOCH);
        m.marcarPara(data, hora, "Dra. Teste", Instant.EPOCH);
        return com(m, "id", UUID.randomUUID());
    }

    @Test
    void soEntramVacinasPendentesRetornosEMesversariosDoPeriodo() {
        Crianca c = crianca("João", LocalDate.of(2026, 6, 10));
        List<DoseResponse> doses = List.of(
                dose("Gripe", LocalDate.of(2026, 12, 10), SituacaoVacina.PROXIMA),
                dose("Hepatite A", LocalDate.of(2026, 12, 10), SituacaoVacina.FUTURA),
                dose("Pólio", LocalDate.of(2026, 12, 1), SituacaoVacina.TOMAR_AGORA),
                dose("Já aplicada", LocalDate.of(2026, 12, 20), SituacaoVacina.APLICADA),
                dose("Atrasada de antes", LocalDate.of(2026, 11, 30), SituacaoVacina.ATRASADA),
                dose("Depois do período", LocalDate.of(2027, 1, 1), SituacaoVacina.FUTURA));
        List<ConsultaMarcada> consultas = List.of(consulta(LocalDate.of(2026, 12, 31), null, null));

        List<Compromisso> r = AgendaService.noPeriodo(c, doses, consultas, DE, ATE, HOJE);

        assertThat(r).extracting(Compromisso::tipo, Compromisso::data).containsExactly(
                tuple(TipoCompromisso.VACINA, LocalDate.of(2026, 12, 1)),
                tuple(TipoCompromisso.VACINA, LocalDate.of(2026, 12, 10)),
                tuple(TipoCompromisso.MESVERSARIO, LocalDate.of(2026, 12, 10)),
                tuple(TipoCompromisso.CONSULTA, LocalDate.of(2026, 12, 31)));
        assertThat(r.get(1).titulo()).isEqualTo("2 vacinas");
        assertThat(r.get(1).detalhe()).contains("Gripe", "Hepatite A");
    }

    @Test
    void vacinaDoPeriodoSoFicaAtrasadaDepoisDaToleranciaESemAsQueAguardam() {
        Crianca c = crianca("João", LocalDate.of(2026, 6, 10));
        DoseResponse aguarda = new DoseResponse("penta2", "Penta", "2ª dose", 4, LocalDate.of(2026, 12, 20), null,
                SituacaoVacina.FUTURA, null, null, null, "60 dias depois da dose anterior", true);
        List<DoseResponse> doses = List.of(
                dose("Hepatite A", LocalDate.of(2026, 10, 20), SituacaoVacina.ATRASADA),
                dose("Pólio", LocalDate.of(2026, 12, 1), SituacaoVacina.TOMAR_AGORA), aguarda);

        List<Compromisso> r = AgendaService.noPeriodo(c, doses, List.of(), LocalDate.of(2026, 10, 1), ATE, HOJE).stream()
                .filter(x -> x.tipo() == TipoCompromisso.VACINA).toList();

        assertThat(r).extracting(Compromisso::titulo, Compromisso::atrasado)
                .containsExactly(tuple("Vacina: Hepatite A", true), tuple("Vacina: Pólio", false));
    }

    @Test
    void mesversarioNasBordasDoPeriodoENaoONascimento() {
        Crianca c = crianca("Ana", LocalDate.of(2026, 11, 1));

        assertThat(AgendaService.noPeriodo(c, List.of(), List.of(), DE, ATE, HOJE))
                .extracting(Compromisso::tipo, Compromisso::data)
                .containsExactly(tuple(TipoCompromisso.MESVERSARIO, LocalDate.of(2026, 12, 1)));
        assertThat(AgendaService.noPeriodo(crianca("Bia", LocalDate.of(2026, 12, 1)), List.of(), List.of(), DE, ATE, HOJE))
                .isEmpty();
    }

    @Test
    void usaSoAsCriancasDasFamiliasDoUsuarioInformado() {
        CriancaService criancas = mock(CriancaService.class);
        FamiliaService familias = mock(FamiliaService.class);
        VacinaAplicadaRepository vacinas = mock(VacinaAplicadaRepository.class);
        ConsultaMarcadaRepository consultas = mock(ConsultaMarcadaRepository.class);
        AgendaService service = new AgendaService(criancas, familias, vacinas, consultas,
                Clock.fixed(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
        UUID minhaFamilia = UUID.randomUUID();
        Crianca joao = crianca("João Silva", LocalDate.of(2026, 6, 10));
        ConsultaMarcada consulta = consulta(LocalDate.of(2026, 12, 15), null, null);
        when(familias.idsDoUsuarioSemVerificarAcesso(7L)).thenReturn(List.of(minhaFamilia));
        when(criancas.dasFamiliasSemVerificarAcesso(List.of(minhaFamilia))).thenReturn(List.of(joao));
        when(consultas.findByCriancaIdAndDataBetweenOrderByDataAscHoraAsc(joao.getId(), DE, ATE)).thenReturn(List.of(consulta));

        List<CompromissoDaCrianca> r = service.doUsuario(7L, DE, ATE);

        verify(familias).idsDoUsuarioSemVerificarAcesso(7L);
        verify(familias, never()).idsDoUsuarioSemVerificarAcesso(longThat(id -> id != 7L));
        verify(criancas).dasFamiliasSemVerificarAcesso(List.of(minhaFamilia));
        assertThat(r).allMatch(x -> x.criancaId().equals(joao.getId()) && x.crianca().equals("João Silva"));
        assertThat(r).extracting(x -> x.compromisso().tipo()).containsOnlyOnce(TipoCompromisso.CONSULTA)
                .contains(TipoCompromisso.MESVERSARIO);
    }

    @Test
    void usuarioSemFamiliaNaoTemNada() {
        CriancaService criancas = mock(CriancaService.class);
        FamiliaService familias = mock(FamiliaService.class);
        AgendaService service = new AgendaService(criancas, familias, mock(VacinaAplicadaRepository.class),
                mock(ConsultaMarcadaRepository.class), Clock.systemUTC());
        when(familias.idsDoUsuarioSemVerificarAcesso(anyLong())).thenReturn(List.of());
        when(criancas.dasFamiliasSemVerificarAcesso(List.of())).thenReturn(List.of());

        assertThat(service.doUsuario(9L, DE, ATE)).isEmpty();
    }

    @Test
    void consultasDoMesmoDiaVemPelaHoraComProfissionalESituacao() {
        Crianca c = crianca("Ana", LocalDate.of(2026, 11, 20));
        LocalDate dia = LocalDate.of(2026, 12, 2);
        ConsultaMarcada feita = consulta(dia, LocalTime.of(9, 0), null);
        feita.realizadaEm(UUID.randomUUID(), Instant.EPOCH);
        ConsultaMarcada retorno = consulta(dia, LocalTime.of(14, 30), UUID.randomUUID());
        ConsultaMarcada semHora = consulta(dia, null, null);

        List<Compromisso> r = AgendaService.noPeriodo(c, List.of(), List.of(retorno, feita, semHora), DE, dia, HOJE);

        assertThat(r).extracting(Compromisso::titulo, Compromisso::hora, Compromisso::realizada).containsExactly(
                tuple("Consulta", null, false),
                tuple("Consulta", LocalTime.of(9, 0), true),
                tuple("Consulta de retorno", LocalTime.of(14, 30), false));
        assertThat(r).allSatisfy(x -> {
            assertThat(x.detalhe()).isEqualTo("Dra. Teste");
            assertThat(x.atrasado()).isFalse();
        });
        assertThat(r.getLast().referencias()).containsExactly(retorno.getId().toString());
    }

    @Test
    void naTelaDaCriancaSoAparecemAsConsultasDeHojeEmDiante() {
        Crianca c = crianca("Ana", LocalDate.of(2026, 11, 20));
        List<ConsultaMarcada> abertas = List.of(consulta(HOJE.minusDays(1), null, null), consulta(HOJE, null, null),
                consulta(HOJE.plusDays(200), null, null));

        assertThat(AgendaService.montar(c, List.of(), abertas, HOJE)).filteredOn(x -> x.tipo() == TipoCompromisso.CONSULTA)
                .extracting(Compromisso::dias).containsExactly(0, 200);
    }
}

package com.kowalski.casaapi.crescimento.consulta;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.ConsultaInput;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.ConsultaResponse;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ConsultaServiceTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 23);
    static final Instant AGORA = Instant.parse("2026-12-23T15:00:00Z");

    final ConsultaMarcadaRepository consultas = mock(ConsultaMarcadaRepository.class);
    final CriancaService criancas = mock(CriancaService.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final ConsultaService service = new ConsultaService(consultas, criancas, acesso,
            Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo")));
    final UUID criancaId = UUID.randomUUID();
    final UUID registroId = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(acesso.usuarioId()).thenReturn(7L);
        when(consultas.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    ConsultaMarcada marcada(LocalDate data, LocalTime hora, UUID origemId) {
        ConsultaMarcada m = ConsultaMarcada.nova(criancaId, origemId, 7L, AGORA);
        m.marcarPara(data, hora, "Dra. Teste", AGORA);
        com(m, "id", UUID.randomUUID());
        when(consultas.findById(m.getId())).thenReturn(Optional.of(m));
        return m;
    }

    void abertas(ConsultaMarcada... marcadas) {
        when(consultas.findByCriancaIdAndRegistroIdIsNullOrderByDataAscHoraAsc(criancaId)).thenReturn(List.of(marcadas));
    }

    ConsultaMarcada salva() {
        ArgumentCaptor<ConsultaMarcada> c = ArgumentCaptor.forClass(ConsultaMarcada.class);
        verify(consultas).save(c.capture());
        return c.getValue();
    }

    @Test
    void listaAsAbertasComOsDiasQueFaltamOuJaPassaram() {
        abertas(marcada(HOJE.minusDays(3), null, registroId), marcada(HOJE.plusDays(18), LocalTime.of(14, 30), null));

        List<ConsultaResponse> r = service.abertas(criancaId);

        verify(criancas).carregar(criancaId, false);
        assertThat(r).extracting(ConsultaResponse::dias).containsExactly(-3, 18);
        assertThat(r).extracting(ConsultaResponse::retorno).containsExactly(true, false);
        assertThat(r.getLast().hora()).isEqualTo(LocalTime.of(14, 30));
        assertThat(r.getLast().profissional()).isEqualTo("Dra. Teste");
    }

    @Test
    void marcaSemPrecisarDeConsultaAnterior() {
        ConsultaResponse r = service.marcar(criancaId, new ConsultaInput(HOJE.plusDays(5), LocalTime.of(9, 0), "UBS Teste"));

        verify(criancas).carregar(criancaId, true);
        ConsultaMarcada m = salva();
        assertThat(m.getCriancaId()).isEqualTo(criancaId);
        assertThat(m.getCriadoPor()).isEqualTo(7L);
        assertThat(m.getCriadoEm()).isEqualTo(AGORA);
        assertThat(m.getAtualizadoEm()).isEqualTo(AGORA);
        assertThat(m.ehRetorno()).isFalse();
        assertThat(m.aberta()).isTrue();
        assertThat(r.data()).isEqualTo(HOJE.plusDays(5));
        assertThat(r.dias()).isEqualTo(5);
    }

    @Test
    void marcaNoMaximoDoisAnosAFrente() {
        service.marcar(criancaId, new ConsultaInput(HOJE.plusYears(2), null, null));
        assertThatThrownBy(() -> service.marcar(criancaId, new ConsultaInput(HOJE.plusYears(2).plusDays(1), null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Marque a consulta para até 2 anos à frente");
        verify(consultas, times(1)).save(any());
    }

    @Test
    void recusaOMesmoDiaEHorarioMasAceitaOutroHorario() {
        abertas(marcada(HOJE.plusDays(5), LocalTime.of(9, 0), null), marcada(HOJE.plusDays(6), null, null));

        assertThatThrownBy(() -> service.marcar(criancaId, new ConsultaInput(HOJE.plusDays(5), LocalTime.of(9, 0), "Outra")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Já existe uma consulta marcada para esse dia e horário");
        assertThatThrownBy(() -> service.marcar(criancaId, new ConsultaInput(HOJE.plusDays(6), null, null)))
                .isInstanceOf(RegraDeNegocioException.class);
        service.marcar(criancaId, new ConsultaInput(HOJE.plusDays(5), LocalTime.of(15, 0), null));

        assertThat(salva().getHora()).isEqualTo(LocalTime.of(15, 0));
    }

    @Test
    void remarcaMudandoDataHoraEProfissional() {
        ConsultaMarcada m = marcada(HOJE.minusDays(2), null, registroId);
        abertas(m);

        ConsultaResponse r = service.remarcar(criancaId, m.getId(), new ConsultaInput(HOJE.plusDays(1), LocalTime.of(8, 0), null));

        verify(criancas).carregar(criancaId, true);
        assertThat(m.getData()).isEqualTo(HOJE.plusDays(1));
        assertThat(m.getHora()).isEqualTo(LocalTime.of(8, 0));
        assertThat(m.getProfissional()).isNull();
        assertThat(m.ehRetorno()).isTrue();
        assertThat(r.dias()).isEqualTo(1);
    }

    @Test
    void remarcarSemMudarOHorarioNaoSeChocaComElaMesma() {
        ConsultaMarcada m = marcada(HOJE.plusDays(1), null, null);
        abertas(m);

        service.remarcar(criancaId, m.getId(), new ConsultaInput(HOJE.plusDays(1), null, "Outro local"));

        assertThat(m.getProfissional()).isEqualTo("Outro local");
    }

    @Test
    void remarcarParaODiaDeOutraERecusado() {
        ConsultaMarcada m = marcada(HOJE.plusDays(1), null, null);
        abertas(m, marcada(HOJE.plusDays(2), null, null));

        assertThatThrownBy(() -> service.remarcar(criancaId, m.getId(), new ConsultaInput(HOJE.plusDays(2), null, null)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(m.getData()).isEqualTo(HOJE.plusDays(1));
    }

    @Test
    void desmarcarApagaAAberta() {
        ConsultaMarcada m = marcada(HOJE.plusDays(1), null, null);

        service.desmarcar(criancaId, m.getId());

        verify(criancas).carregar(criancaId, true);
        verify(consultas).delete(m);
    }

    @Test
    void consultaJaRegistradaNaoMudaNemSaiNemERegistradaDeNovo() {
        ConsultaMarcada m = marcada(HOJE.minusDays(1), null, null);
        m.realizadaEm(registroId, AGORA);

        assertThatThrownBy(() -> service.desmarcar(criancaId, m.getId()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Esta consulta já foi registrada");
        assertThatThrownBy(() -> service.remarcar(criancaId, m.getId(), new ConsultaInput(HOJE, null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Esta consulta já foi registrada");
        assertThatThrownBy(() -> service.realizar(criancaId, m.getId(), UUID.randomUUID()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Esta consulta já foi registrada");
        verify(consultas, never()).delete(any());
        assertThat(m.getRegistroId()).isEqualTo(registroId);
    }

    @Test
    void consultaDeOutraCriancaOuInexistenteNaoEEncontrada() {
        ConsultaMarcada m = marcada(HOJE.plusDays(1), null, null);
        UUID outra = UUID.randomUUID();

        assertThatThrownBy(() -> service.desmarcar(outra, m.getId())).isInstanceOf(NaoEncontradoException.class);
        assertThatThrownBy(() -> service.remarcar(outra, m.getId(), new ConsultaInput(HOJE, null, null)))
                .isInstanceOf(NaoEncontradoException.class);
        assertThatThrownBy(() -> service.realizar(outra, m.getId(), registroId)).isInstanceOf(NaoEncontradoException.class);
        assertThatThrownBy(() -> service.desmarcar(criancaId, UUID.randomUUID()))
                .isInstanceOf(NaoEncontradoException.class).hasMessage("Consulta marcada não encontrada");
    }

    @Test
    void quemSoPodeVerNaoAlteraNada() {
        ConsultaMarcada m = marcada(HOJE.plusDays(1), null, null);
        when(criancas.carregar(criancaId, true)).thenThrow(new SemPermissaoException("Só os responsáveis"));

        assertThatThrownBy(() -> service.marcar(criancaId, new ConsultaInput(HOJE, null, null)))
                .isInstanceOf(SemPermissaoException.class);
        assertThatThrownBy(() -> service.remarcar(criancaId, m.getId(), new ConsultaInput(HOJE, null, null)))
                .isInstanceOf(SemPermissaoException.class);
        assertThatThrownBy(() -> service.desmarcar(criancaId, m.getId())).isInstanceOf(SemPermissaoException.class);
        verify(consultas, never()).save(any());
        verify(consultas, never()).delete(any());
    }

    @Test
    void realizarFechaAMarcadaMesmoAntesDaData() {
        ConsultaMarcada m = marcada(HOJE.plusDays(10), null, null);

        service.realizar(criancaId, m.getId(), registroId);

        assertThat(m.aberta()).isFalse();
        assertThat(m.getRegistroId()).isEqualTo(registroId);
    }

    @Test
    void realizarDeNovoComOMesmoRegistroNaoFalha() {
        ConsultaMarcada m = marcada(HOJE, null, null);
        m.realizadaEm(registroId, AGORA);

        service.realizar(criancaId, m.getId(), registroId);

        assertThat(m.getRegistroId()).isEqualTo(registroId);
    }

    @Test
    void reabreAsQueORegistroTinhaFechado() {
        ConsultaMarcada m = marcada(HOJE, null, null);
        m.realizadaEm(registroId, AGORA);
        when(consultas.findByRegistroId(registroId)).thenReturn(List.of(m));

        service.reabrirDo(registroId);

        assertThat(m.aberta()).isTrue();
    }

    @Test
    void retornoNovoMarcaAConsultaComOMesmoProfissional() {
        service.definirRetorno(criancaId, registroId, HOJE.plusDays(30), "Dra. Teste");

        ConsultaMarcada m = salva();
        assertThat(m.ehRetorno()).isTrue();
        assertThat(m.getOrigemId()).isEqualTo(registroId);
        assertThat(m.getData()).isEqualTo(HOJE.plusDays(30));
        assertThat(m.getProfissional()).isEqualTo("Dra. Teste");
    }

    @Test
    void retornoQueMudaDeDataMudaAMarcadaSemPerderHoraNemLocal() {
        ConsultaMarcada m = marcada(HOJE.plusDays(30), LocalTime.of(10, 0), registroId);
        when(consultas.findFirstByOrigemIdAndRegistroIdIsNull(registroId)).thenReturn(Optional.of(m));

        service.definirRetorno(criancaId, registroId, HOJE.plusDays(40), "Outro");

        assertThat(m.getData()).isEqualTo(HOJE.plusDays(40));
        assertThat(m.getHora()).isEqualTo(LocalTime.of(10, 0));
        assertThat(m.getProfissional()).isEqualTo("Dra. Teste");
        verify(consultas, never()).delete(any());
    }

    @Test
    void retornoTiradoOuNoPassadoTiraAMarcada() {
        ConsultaMarcada m = marcada(HOJE.plusDays(30), null, registroId);
        when(consultas.findFirstByOrigemIdAndRegistroIdIsNull(registroId)).thenReturn(Optional.of(m));

        service.definirRetorno(criancaId, registroId, null, null);
        service.definirRetorno(criancaId, registroId, HOJE.minusDays(1), null);

        verify(consultas, times(2)).delete(m);
        verify(consultas, never()).save(any());
    }

    @Test
    void retornoDeHojeAindaMarcaEOPassadoNao() {
        service.definirRetorno(criancaId, registroId, HOJE.minusDays(1), null);
        verify(consultas, never()).save(any());

        service.definirRetorno(criancaId, registroId, HOJE, null);
        assertThat(salva().getData()).isEqualTo(HOJE);
    }

    @Test
    void retornoParaODiaQueJaTemConsultaMarcadaNaoDuplica() {
        abertas(marcada(HOJE.plusDays(30), LocalTime.of(9, 0), null));

        service.definirRetorno(criancaId, registroId, HOJE.plusDays(30), "Dra. Teste");

        verify(consultas, never()).save(any());
    }

    @Test
    void trocarAConsultaDoRegistroReabreAAnterior() {
        ConsultaMarcada anterior = marcada(HOJE, null, null);
        anterior.realizadaEm(registroId, AGORA);
        ConsultaMarcada escolhida = marcada(HOJE.plusDays(5), null, null);
        when(consultas.findByRegistroId(registroId)).thenReturn(List.of(anterior));

        service.realizar(criancaId, escolhida.getId(), registroId);

        assertThat(anterior.aberta()).isTrue();
        assertThat(escolhida.getRegistroId()).isEqualTo(registroId);
    }

    @Test
    void trocaRecusadaNaoReabreAAnterior() {
        ConsultaMarcada anterior = marcada(HOJE, null, null);
        anterior.realizadaEm(registroId, AGORA);
        ConsultaMarcada deOutroRegistro = marcada(HOJE.plusDays(5), null, null);
        deOutroRegistro.realizadaEm(UUID.randomUUID(), AGORA);
        when(consultas.findByRegistroId(registroId)).thenReturn(List.of(anterior));

        assertThatThrownBy(() -> service.realizar(criancaId, deOutroRegistro.getId(), registroId))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(anterior.getRegistroId()).isEqualTo(registroId);
    }

    @Test
    void registroNaoFechaORetornoQueEleMesmoMarcou() {
        ConsultaMarcada retorno = marcada(HOJE.plusDays(30), null, registroId);

        assertThatThrownBy(() -> service.realizar(criancaId, retorno.getId(), registroId))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Esta consulta é o retorno marcado por este mesmo registro");

        assertThat(retorno.aberta()).isTrue();
    }

    @Test
    void retornoMudadoParaHorarioOcupadoFicaSoComAQueJaEstavaMarcada() {
        ConsultaMarcada retorno = marcada(HOJE.plusDays(30), null, registroId);
        ConsultaMarcada outra = marcada(HOJE.plusDays(40), null, null);
        when(consultas.findFirstByOrigemIdAndRegistroIdIsNull(registroId)).thenReturn(Optional.of(retorno));
        abertas(retorno, outra);

        service.definirRetorno(criancaId, registroId, HOJE.plusDays(40), null);

        verify(consultas).delete(retorno);
        verify(consultas, never()).delete(outra);
    }

    @Test
    void retornoMudadoParaDiaComOutroHorarioOuLivreContinuaMarcado() {
        ConsultaMarcada retorno = marcada(HOJE.plusDays(30), LocalTime.of(9, 0), registroId);
        when(consultas.findFirstByOrigemIdAndRegistroIdIsNull(registroId)).thenReturn(Optional.of(retorno));
        abertas(retorno, marcada(HOJE.plusDays(40), LocalTime.of(14, 30), null));

        service.definirRetorno(criancaId, registroId, HOJE.plusDays(40), null);
        assertThat(retorno.getData()).isEqualTo(HOJE.plusDays(40));

        service.definirRetorno(criancaId, registroId, HOJE.plusDays(41), null);
        assertThat(retorno.getData()).isEqualTo(HOJE.plusDays(41));
        verify(consultas, never()).delete(any());
    }
}

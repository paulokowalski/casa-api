package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.agenda.AgendaDtos.CompromissoInput;
import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MinhaAgendaServiceTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    final CompromissoRepository compromissos = mock(CompromissoRepository.class);
    final FontesDaAgenda fontes = mock(FontesDaAgenda.class);
    final PessoaService pessoas = mock(PessoaService.class);
    final Telegram telegram = mock(Telegram.class);
    final MinhaAgendaService service = new MinhaAgendaService(compromissos, fontes, pessoas, new UsuarioLogado(), telegram,
            Clock.fixed(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    final Pessoa eu = new Pessoa();

    @BeforeEach
    void logar() {
        Login.como(7L, "Paulo", Papel.USUARIO);
        com(eu, "id", 7L);
        when(pessoas.referencia(7L)).thenReturn(eu);
        when(compromissos.save(any())).thenAnswer(i -> {
            Compromisso c = i.getArgument(0);
            ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
            return c;
        });
    }

    @AfterEach
    void sair() {
        SecurityContextHolder.clearContext();
    }

    static CompromissoInput input(String titulo, LocalDate data, LocalTime hora, Alerta alerta) {
        return new CompromissoInput(titulo, data, hora, " Clínica ", null, alerta);
    }

    Compromisso existente(Long dono) {
        Compromisso c = Compromisso.novo(dono, java.time.Instant.parse("2026-12-01T12:00:00Z"));
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        c.definir("Dentista", HOJE, null, null, null, null, Alerta.NO_DIA);
        return c;
    }

    @Test
    void criaParaOUsuarioLogado() {
        ItemAgenda r = service.criar(input(" Dentista ", HOJE.plusDays(3), LocalTime.of(14, 30), Alerta.UMA_HORA_ANTES));

        assertThat(r.titulo()).isEqualTo("Dentista");
        assertThat(r.local()).isEqualTo("Clínica");
        assertThat(r.tipo()).isEqualTo(TipoItem.COMPROMISSO);
        verify(compromissos).save(argThat(c -> c.getPessoaId().equals(7L)
                && c.getCriadoEm().equals(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC))
                && c.getAtualizadoEm().equals(c.getCriadoEm())));
    }

    @Test
    void alertaPadraoENoDia() {
        assertThat(service.criar(input("Dentista", HOJE, null, null)).alerta()).isEqualTo(Alerta.NO_DIA);
    }

    @Test
    void alertaNaHoraExigeHora() {
        assertThatThrownBy(() -> service.criar(input("Dentista", HOJE, null, Alerta.NA_HORA)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("hora");
    }

    @Test
    void localEObservacaoEmBrancoSaoGravadosComoNulos() {
        ItemAgenda r = service.criar(new CompromissoInput("Dentista", HOJE, null, "   ", "", null));

        assertThat(r.local()).isNull();
        assertThat(r.detalhe()).isNull();
    }

    @Test
    void naoMexeNoCompromissoDeOutraPessoa() {
        Compromisso alheio = existente(99L);
        when(compromissos.findById(alheio.getId())).thenReturn(Optional.of(alheio));

        assertThatThrownBy(() -> service.marcarConcluido(alheio.getId(), true)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.excluir(alheio.getId())).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(alheio.isConcluido()).isFalse();
    }

    @Test
    void juntaCompromissosEAutomaticosEmOrdem() {
        Compromisso c = existente(7L);
        c.definir("Dentista", HOJE.plusDays(2), null, LocalTime.of(9, 0), null, null, Alerta.NO_DIA);
        ItemAgenda conta = new ItemAgenda("conta:1", TipoItem.CONTA, HOJE.plusDays(1), null, "Energia", null, null,
                BigDecimal.TEN, false, null, null, "/gestao-financeira");
        when(compromissos.queTocamOPeriodo(7L, HOJE, HOJE.plusDays(30))).thenReturn(List.of(c));
        when(fontes.automaticos(eu, HOJE, HOJE.plusDays(30))).thenReturn(List.of(conta));

        assertThat(service.itens(HOJE, HOJE.plusDays(30))).extracting(ItemAgenda::titulo).containsExactly("Energia", "Dentista");
    }

    @Test
    void periodoLimitado() {
        assertThatThrownBy(() -> service.itens(HOJE, HOJE.plusDays(500))).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.itens(HOJE, HOJE.minusDays(1))).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void testeDoTelegramExigeChat() {
        when(telegram.disponivel()).thenReturn(true);

        assertThatThrownBy(service::testarTelegram).isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("chat");
    }

    static CompromissoInput ferias(LocalDate de, LocalDate ate, LocalTime hora, Alerta alerta) {
        return new CompromissoInput("Férias", de, hora, null, null, alerta, ate);
    }

    @Test
    void periodoDeVariosDiasGuardaOUltimoDiaESemHora() {
        ItemAgenda r = service.criar(ferias(HOJE.plusDays(10), HOJE.plusDays(24), LocalTime.of(9, 0), Alerta.NA_VESPERA));

        assertThat(r.data()).isEqualTo(HOJE.plusDays(10));
        assertThat(r.dataFim()).isEqualTo(HOJE.plusDays(24));
        assertThat(r.hora()).isNull();
        assertThat(r.alerta()).isEqualTo(Alerta.NA_VESPERA);
    }

    @Test
    void ultimoDiaIgualAoPrimeiroEUmDiaSo() {
        assertThat(service.criar(ferias(HOJE, HOJE, null, Alerta.NO_DIA)).dataFim()).isNull();
    }

    @Test
    void periodoNaoTerminaAntesDeComecarNemPassaDeUmAno() {
        assertThatThrownBy(() -> service.criar(ferias(HOJE, HOJE.minusDays(1), null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("antes do primeiro");
        assertThatThrownBy(() -> service.criar(ferias(HOJE, HOJE.plusDays(400), null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("até 366 dias");
    }

    @Test
    void periodoNaoAceitaAlertaComHora() {
        assertThatThrownBy(() -> service.criar(ferias(HOJE, HOJE.plusDays(5), null, Alerta.UMA_HORA_ANTES)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("período não tem hora");
    }

    @Test
    void periodoQueComecouAntesApareceNaConsulta() {
        Compromisso c = existente(7L);
        c.definir("Férias", HOJE.minusDays(3), HOJE.plusDays(4), null, null, null, Alerta.NO_DIA);
        when(compromissos.queTocamOPeriodo(7L, HOJE, HOJE.plusDays(30))).thenReturn(List.of(c));
        when(fontes.automaticos(eu, HOJE, HOJE.plusDays(30))).thenReturn(List.of());

        assertThat(service.itens(HOJE, HOJE.plusDays(30))).singleElement().satisfies(i -> {
            assertThat(i.data()).isEqualTo(HOJE.minusDays(3));
            assertThat(i.dataFim()).isEqualTo(HOJE.plusDays(4));
        });
    }

    static CompromissoInput repetindo(LocalDate data, Repeticao repeticao, LocalDate ate) {
        return new CompromissoInput("Aula", data, LocalTime.of(19, 0), null, null, Alerta.UMA_HORA_ANTES, null, repeticao, ate);
    }

    @Test
    void compromissoQueSeRepeteApareceEmCadaDataDoPeriodo() {
        Compromisso c = existente(7L);
        c.definir("Aula", HOJE.minusDays(14), null, LocalTime.of(19, 0), null, null, Alerta.NO_DIA, Repeticao.SEMANAL, null);
        when(compromissos.queTocamOPeriodo(7L, HOJE, HOJE.plusDays(13))).thenReturn(List.of(c));
        when(fontes.automaticos(eu, HOJE, HOJE.plusDays(13))).thenReturn(List.of());

        List<ItemAgenda> itens = service.itens(HOJE, HOJE.plusDays(13));

        assertThat(itens).extracting(ItemAgenda::data).containsExactly(HOJE, HOJE.plusDays(7));
        assertThat(itens).extracting(ItemAgenda::chave).doesNotHaveDuplicates()
                .allMatch(k -> k.startsWith("compromisso:" + c.getId() + ":"));
        assertThat(itens.getFirst().repeteDesde()).isEqualTo(HOJE.minusDays(14));
        assertThat(itens.getFirst().repeticao()).isEqualTo(Repeticao.SEMANAL);
    }

    @Test
    void guardaARepeticaoEOFim() {
        ItemAgenda r = service.criar(repetindo(HOJE, Repeticao.MENSAL, HOJE.plusMonths(6)));

        assertThat(r.repeticao()).isEqualTo(Repeticao.MENSAL);
        assertThat(r.repetirAte()).isEqualTo(HOJE.plusMonths(6));
        assertThat(r.chave()).endsWith(":" + HOJE);
    }

    @Test
    void repeticaoNaoValeParaPeriodoNemTerminaAntesDeComecar() {
        CompromissoInput periodo = new CompromissoInput("Férias", HOJE, null, null, null, Alerta.NO_DIA, HOJE.plusDays(5),
                Repeticao.ANUAL, null);
        assertThatThrownBy(() -> service.criar(periodo)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("período");
        assertThatThrownBy(() -> service.criar(repetindo(HOJE, Repeticao.SEMANAL, HOJE.minusDays(1))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("termina antes");
    }

    @Test
    void compromissoQueSeRepeteNaoEMarcadoComoFeito() {
        Compromisso c = existente(7L);
        c.definir("Aula", HOJE, null, null, null, null, Alerta.NO_DIA, Repeticao.SEMANAL, null);
        when(compromissos.findById(c.getId())).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.marcarConcluido(c.getId(), true)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(c.isConcluido()).isFalse();
    }
}

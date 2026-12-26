package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.agenda.GoogleDtos.Calendario;
import com.kowalski.casaapi.agenda.GoogleDtos.Evento;
import com.kowalski.casaapi.agenda.GoogleDtos.Momento;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SincronizacaoGoogleTest {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    static final LocalDate HOJE = LocalDate.of(2026, 12, 3);

    final ContaGoogleRepository contas = mock(ContaGoogleRepository.class);
    final EventoGoogleRepository eventos = mock(EventoGoogleRepository.class);
    final ItemEnviadoGoogleRepository enviados = mock(ItemEnviadoGoogleRepository.class);
    final GoogleApi google = mock(GoogleApi.class);
    final CofreDeTokens cofre = mock(CofreDeTokens.class);
    final MinhaAgendaService agenda = mock(MinhaAgendaService.class);
    final PessoaService pessoas = mock(PessoaService.class);
    final SincronizacaoGoogle sync = new SincronizacaoGoogle(contas, eventos, enviados, google, cofre,
            new GoogleProperties("id", "s", "k", null), agenda, pessoas, new TransactionTemplate(mock(PlatformTransactionManager.class)),
            Clock.fixed(HOJE.atTime(12, 0).atZone(FUSO).toInstant(), FUSO));
    final ContaGoogle conta = new ContaGoogle(7L, "cifrado", "eu@gmail.com", Instant.EPOCH);
    final Pessoa pessoa = new Pessoa();
    final List<ItemEnviadoGoogle> jaEnviados = new ArrayList<>();

    static final ItemAgenda CONTA = new ItemAgenda("conta:1", TipoItem.CONTA, HOJE.plusDays(5), null, "Energia", null, null,
            new BigDecimal("100.00"), false, null, null, "/gestao-financeira");

    @BeforeEach
    void preparar() {
        com(pessoa, "id", 7L);
        conta.usarCalendarioCasa("casa-id");
        when(contas.findById(7L)).thenReturn(Optional.of(conta));
        when(cofre.decifrar("cifrado")).thenReturn("refresh");
        when(google.acesso("refresh")).thenReturn("acesso");
        when(pessoas.referencia(7L)).thenReturn(pessoa);
        when(pessoas.estaAtiva(7L)).thenReturn(true);
        when(enviados.findByIdPessoaId(7L)).thenReturn(jaEnviados);
        when(google.calendarios("acesso")).thenReturn(List.of(
                new Calendario("eu@gmail.com", "Eu", true, true, "owner"),
                new Calendario("casa-id", "Casa", true, false, "owner"),
                new Calendario("oculta", "Oculta", false, false, "owner")));
        when(google.eventos(eq("acesso"), anyString(), any(), any())).thenReturn(List.of());
        when(google.criarEvento(eq("acesso"), eq("casa-id"), any())).thenReturn("novo-evento");
    }

    @Test
    void trazOsEventosDasAgendasVisiveisMenosACasaEOsFeriados() {
        when(google.eventos(eq("acesso"), eq("eu@gmail.com"), any(), any())).thenReturn(List.of(
                new Evento("e1", "confirmed", "Reunião", null, null, new Momento("2026-12-10", null, null), null)));
        when(google.eventos(eq("acesso"), eq(ConversaoGoogle.FERIADOS_DO_BRASIL), any(), any())).thenReturn(List.of(
                new Evento("natal", "confirmed", "Natal", null, null, new Momento("2026-12-25", null, null), null)));
        when(agenda.itensDa(pessoa, HOJE.minusDays(31), HOJE.plusDays(366))).thenReturn(List.of());

        sync.sincronizar(7L);

        verify(google, never()).eventos(eq("acesso"), eq("casa-id"), any(), any());
        verify(google, never()).eventos(eq("acesso"), eq("oculta"), any(), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<EventoGoogleSalvo>> salvos = ArgumentCaptor.forClass(List.class);
        verify(eventos).apagarDaPessoa(7L);
        verify(eventos).saveAll(salvos.capture());
        assertThat(salvos.getValue()).extracting(EventoGoogleSalvo::getTitulo).containsExactlyInAnyOrder("Reunião", "Natal");
        assertThat(salvos.getValue()).filteredOn(EventoGoogleSalvo::isFeriado).extracting(EventoGoogleSalvo::getTitulo).containsExactly("Natal");
        assertThat(conta.getErro()).isNull();
        assertThat(conta.getSincronizadoEm()).isNotNull();
    }

    @Test
    void criaNoGoogleSoOQueMudouEApagaOQueSumiu() {
        String hashAtual = ConversaoGoogle.hash(ConversaoGoogle.paraGoogle(CONTA, FUSO));
        ItemAgenda igual = new ItemAgenda("conta:2", TipoItem.CONTA, HOJE.plusDays(6), null, "Água", null, null,
                new BigDecimal("50.00"), false, null, null, "/gestao-financeira");
        ItemAgenda mudou = new ItemAgenda("conta:3", TipoItem.CONTA, HOJE.plusDays(7), null, "Internet", null, null,
                new BigDecimal("99.00"), true, null, null, "/gestao-financeira");
        jaEnviados.add(new ItemEnviadoGoogle(new ItemEnviadoGoogle.Id(7L, "conta:2"), "ev2", igual.data(),
                ConversaoGoogle.hash(ConversaoGoogle.paraGoogle(igual, FUSO))));
        jaEnviados.add(new ItemEnviadoGoogle(new ItemEnviadoGoogle.Id(7L, "conta:3"), "ev3", mudou.data(), "hash-antigo"));
        jaEnviados.add(new ItemEnviadoGoogle(new ItemEnviadoGoogle.Id(7L, "compromisso:sumiu"), "ev4", HOJE, "h"));
        jaEnviados.add(new ItemEnviadoGoogle(new ItemEnviadoGoogle.Id(7L, "conta:velha"), "ev5", HOJE.minusDays(40), "h"));
        ItemAgenda doGoogle = new ItemAgenda("google:x", TipoItem.GOOGLE, HOJE, null, "Reunião", null, null, null, false, null,
                Alerta.NO_DIA, "https://calendar.google.com");
        when(agenda.itensDa(pessoa, HOJE.minusDays(31), HOJE.plusDays(366))).thenReturn(List.of(CONTA, igual, mudou, doGoogle));
        when(google.atualizarEvento(eq("acesso"), eq("casa-id"), eq("ev3"), any())).thenReturn(true);

        sync.sincronizar(7L);

        verify(google, times(1)).criarEvento(eq("acesso"), eq("casa-id"), any());
        verify(enviados).save(argThat(i -> i.getId().chave().equals("conta:1") && i.getEventoId().equals("novo-evento")
                && i.getHash().equals(hashAtual)));
        verify(google, never()).atualizarEvento(any(), any(), eq("ev2"), any());
        verify(google).atualizarEvento(eq("acesso"), eq("casa-id"), eq("ev3"), any());
        verify(google).excluirEvento("acesso", "casa-id", "ev4");
        verify(google, never()).excluirEvento(any(), any(), eq("ev5"));
        verify(enviados).delete(argThat(i -> i.getEventoId().equals("ev5")));
    }

    @Test
    void eventoApagadoNoGoogleECriadoDeNovo() {
        jaEnviados.add(new ItemEnviadoGoogle(new ItemEnviadoGoogle.Id(7L, "conta:1"), "apagado", CONTA.data(), "hash-antigo"));
        when(agenda.itensDa(pessoa, HOJE.minusDays(31), HOJE.plusDays(366))).thenReturn(List.of(CONTA));
        when(google.atualizarEvento(any(), any(), eq("apagado"), any())).thenReturn(false);

        sync.sincronizar(7L);

        verify(enviados).save(argThat(i -> i.getEventoId().equals("novo-evento")));
    }

    @Test
    void agendaCasaApagadaPeloUsuarioECriadaDeNovo() {
        conta.usarCalendarioCasa("apagada");
        when(google.criarCalendario("acesso", "Casa", "America/Sao_Paulo")).thenReturn("casa-id");
        when(agenda.itensDa(any(), any(), any())).thenReturn(List.of(CONTA));

        sync.sincronizar(7L);

        verify(enviados).apagarDaPessoa(7L);
        assertThat(conta.getCalendarioCasaId()).isEqualTo("casa-id");
        verify(google).criarEvento(eq("acesso"), eq("casa-id"), any());
    }

    @Test
    void sincronizacaoAgendadaPulaQuemEstaBloqueadoESegueComAsOutrasPessoas() {
        ContaGoogle daBloqueada = new ContaGoogle(8L, "cifrado-8", "bloqueada@gmail.com", Instant.EPOCH);
        when(contas.findById(8L)).thenReturn(Optional.of(daBloqueada));
        when(contas.findAll()).thenReturn(List.of(daBloqueada, conta));
        when(pessoas.estaAtiva(8L)).thenReturn(false);

        sync.sincronizarTodas();

        verify(cofre, never()).decifrar("cifrado-8");
        verify(eventos, never()).apagarDaPessoa(8L);
        assertThat(daBloqueada.getErro()).isNull();
        verify(eventos).apagarDaPessoa(7L);
    }

    @Test
    void quemEDesbloqueadoVoltaASincronizar() {
        when(pessoas.estaAtiva(7L)).thenReturn(false, true);

        sync.sincronizar(7L);
        verifyNoInteractions(google);

        sync.sincronizar(7L);
        verify(eventos).apagarDaPessoa(7L);
        assertThat(conta.getErro()).isNull();
    }

    @Test
    void acaoExclusivaEsperaASincronizacaoTerminar() throws Exception {
        var dentro = new java.util.concurrent.CountDownLatch(1);
        var liberar = new java.util.concurrent.CountDownLatch(1);
        var ordem = new java.util.concurrent.CopyOnWriteArrayList<String>();
        Thread sincronizando = Thread.ofVirtual().start(() -> sync.semSincronizarAoMesmoTempo(() -> {
            dentro.countDown();
            try {
                liberar.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            ordem.add("sincronizou");
        }));
        dentro.await();
        Thread desconectando = Thread.ofVirtual().start(() -> sync.semSincronizarAoMesmoTempo(() -> ordem.add("desconectou")));
        Thread.sleep(100);
        assertThat(ordem).isEmpty();

        liberar.countDown();
        sincronizando.join();
        desconectando.join();

        assertThat(ordem).containsExactly("sincronizou", "desconectou");
    }

    @Test
    void acessoRevogadoFicaRegistradoParaOUsuario() {
        when(google.acesso("refresh")).thenThrow(new GoogleApi.AcessoNegado());

        sync.sincronizar(7L);

        assertThat(conta.getErro()).contains("conecte de novo");
        verifyNoInteractions(eventos);
    }
}

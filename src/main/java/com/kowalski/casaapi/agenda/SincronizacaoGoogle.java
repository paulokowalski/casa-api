package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.GoogleDtos.Calendario;
import com.kowalski.casaapi.agenda.GoogleDtos.CorpoEvento;
import com.kowalski.casaapi.agenda.GoogleDtos.Evento;
import com.kowalski.casaapi.pessoa.PessoaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

import java.time.*;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class SincronizacaoGoogle {

    static final int DIAS_PASSADOS = 31;
    static final int DIAS_FUTUROS = 366;
    static final String NOME_DA_AGENDA = "Casa";

    private final ContaGoogleRepository contas;
    private final EventoGoogleRepository eventos;
    private final ItemEnviadoGoogleRepository enviados;
    private final GoogleApi google;
    private final CofreDeTokens cofre;
    private final GoogleProperties props;
    private final MinhaAgendaService agenda;
    private final PessoaService pessoas;
    private final TransactionTemplate tx;
    private final Clock relogio;
    private final ReentrantLock trava = new ReentrantLock();

    @Scheduled(cron = "${agenda.google-cron:0 */10 * * * *}", zone = "America/Sao_Paulo")
    public void sincronizarTodas() {
        if (!props.configurado() || !trava.tryLock()) return;
        try {
            contas.findAll().forEach(c -> sincronizar(c.getPessoaId()));
        } finally {
            trava.unlock();
        }
    }

    public void sincronizarEmSegundoPlano(Long pessoaId) {
        Thread.ofVirtual().name("google-" + pessoaId).start(() -> semSincronizarAoMesmoTempo(() -> sincronizar(pessoaId)));
    }

    public void semSincronizarAoMesmoTempo(Runnable acao) {
        trava.lock();
        try {
            acao.run();
        } finally {
            trava.unlock();
        }
    }

    void sincronizar(Long pessoaId) {
        ContaGoogle conta = contas.findById(pessoaId).orElse(null);
        if (conta == null || !pessoas.estaAtiva(pessoaId)) return;
        try {
            String acesso = google.acesso(cofre.decifrar(conta.getRefreshTokenCifrado()));
            ZoneId fuso = relogio.getZone();
            LocalDate hoje = LocalDate.now(relogio);
            LocalDate de = hoje.minusDays(DIAS_PASSADOS);
            LocalDate ate = hoje.plusDays(DIAS_FUTUROS);
            List<Calendario> calendarios = google.calendarios(acesso);
            trazer(conta, acesso, calendarios, de, ate, fuso);
            enviar(conta, acesso, calendarios, de, ate, fuso);
            tx.executeWithoutResult(s -> contas.findById(pessoaId).ifPresent(c -> c.sincronizou(Instant.now(relogio))));
        } catch (GoogleApi.AcessoNegado e) {
            registrarErro(pessoaId, "O Google recusou o acesso. Desconecte e conecte de novo.");
        } catch (RuntimeException e) {
            log.warn("Agenda: falha ao sincronizar o Google da pessoa {} ({})", pessoaId, e.getClass().getSimpleName());
            registrarErro(pessoaId, "Falha ao sincronizar com o Google (" + e.getClass().getSimpleName() + "). Tenta de novo sozinho.");
        }
    }

    private void trazer(ContaGoogle conta, String acesso, List<Calendario> calendarios, LocalDate de, LocalDate ate, ZoneId fuso) {
        OffsetDateTime inicio = de.atStartOfDay(fuso).toOffsetDateTime();
        OffsetDateTime fim = ate.plusDays(1).atStartOfDay(fuso).toOffsetDateTime();
        List<EventoGoogleSalvo> novos = new ArrayList<>();
        boolean temFeriados = false;
        for (Calendario c : calendarios) {
            if (!c.visivel() || c.id().equals(conta.getCalendarioCasaId()) || "freeBusyReader".equals(c.accessRole())) continue;
            boolean feriado = ConversaoGoogle.ehFeriados(c.id());
            temFeriados |= feriado;
            for (Evento e : google.eventos(acesso, c.id(), inicio, fim))
                ConversaoGoogle.deGoogle(conta.getPessoaId(), c.id(), c.summary(), feriado, e, fuso).ifPresent(novos::add);
        }
        if (!temFeriados) {
            try {
                for (Evento e : google.eventos(acesso, ConversaoGoogle.FERIADOS_DO_BRASIL, inicio, fim))
                    ConversaoGoogle.deGoogle(conta.getPessoaId(), ConversaoGoogle.FERIADOS_DO_BRASIL, "Feriados no Brasil", true, e, fuso)
                            .ifPresent(novos::add);
            } catch (RestClientException e) {
                log.warn("Agenda: não consegui ler os feriados do Google ({})", e.getClass().getSimpleName());
            }
        }
        tx.executeWithoutResult(s -> {
            eventos.apagarDaPessoa(conta.getPessoaId());
            eventos.saveAll(novos);
        });
    }

    private void enviar(ContaGoogle conta, String acesso, List<Calendario> calendarios, LocalDate de, LocalDate ate, ZoneId fuso) {
        Long pessoaId = conta.getPessoaId();
        String agendaCasa = agendaDaCasa(conta, acesso, calendarios, fuso);
        List<ItemAgenda> itens = agenda.itensDa(pessoas.referencia(pessoaId), de, ate).stream()
                .filter(ConversaoGoogle::vaiParaOGoogle).toList();
        Map<String, ItemEnviadoGoogle> jaEnviados = enviados.findByIdPessoaId(pessoaId).stream()
                .collect(Collectors.toMap(i -> i.getId().chave(), Function.identity()));
        Set<String> atuais = new HashSet<>();
        for (ItemAgenda item : itens) {
            if (!atuais.add(item.chave())) continue;
            CorpoEvento corpo = ConversaoGoogle.paraGoogle(item, fuso);
            String hash = ConversaoGoogle.hash(corpo);
            ItemEnviadoGoogle antes = jaEnviados.get(item.chave());
            if (antes != null && antes.getHash().equals(hash)) continue;
            String eventoId = antes != null && google.atualizarEvento(acesso, agendaCasa, antes.getEventoId(), corpo)
                    ? antes.getEventoId() : google.criarEvento(acesso, agendaCasa, corpo);
            enviados.save(new ItemEnviadoGoogle(new ItemEnviadoGoogle.Id(pessoaId, item.chave()), eventoId, item.data(), hash));
        }
        for (ItemEnviadoGoogle antigo : jaEnviados.values()) {
            if (atuais.contains(antigo.getId().chave())) continue;
            if (antigo.getData().isBefore(de)) {
                enviados.delete(antigo);
                continue;
            }
            google.excluirEvento(acesso, agendaCasa, antigo.getEventoId());
            enviados.delete(antigo);
        }
    }

    private String agendaDaCasa(ContaGoogle conta, String acesso, List<Calendario> calendarios, ZoneId fuso) {
        String atual = conta.getCalendarioCasaId();
        if (atual != null && calendarios.stream().anyMatch(c -> atual.equals(c.id()))) return atual;
        String nova = google.criarCalendario(acesso, NOME_DA_AGENDA, fuso.getId());
        tx.executeWithoutResult(s -> {
            enviados.apagarDaPessoa(conta.getPessoaId());
            contas.findById(conta.getPessoaId()).ifPresent(c -> c.usarCalendarioCasa(nova));
        });
        conta.usarCalendarioCasa(nova);
        return nova;
    }

    private void registrarErro(Long pessoaId, String mensagem) {
        tx.executeWithoutResult(s -> contas.findById(pessoaId).ifPresent(c -> c.falhou(mensagem)));
    }
}

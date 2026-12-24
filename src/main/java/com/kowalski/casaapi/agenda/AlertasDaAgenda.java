package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
@RequiredArgsConstructor
public class AlertasDaAgenda {

    static final Duration TOLERANCIA = Duration.ofHours(6);
    static final Duration ATRASO_QUE_MUDA_O_TEXTO = Duration.ofMinutes(10);
    static final int DIAS_GUARDANDO_ENVIADOS = 60;
    static final int DIAS_ANTES_DA_VACINA = 7;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    record Envio(String chave, LocalDateTime momento, String texto) {
    }

    private final PessoaService pessoas;
    private final MinhaAgendaService agenda;
    private final AvisosDoCuidado avisosDoCuidado;
    private final AlertaEnviadoRepository enviados;
    private final Telegram telegram;
    private final Clock relogio;
    private final ReentrantLock enviando = new ReentrantLock();

    @Scheduled(cron = "${agenda.alertas-cron:0 */5 * * * *}", zone = "America/Sao_Paulo")
    public void enviarPendentes() {
        if (!telegram.disponivel() || !enviando.tryLock()) return;
        try {
            LocalDateTime agora = LocalDateTime.now(relogio);
            for (Pessoa p : pessoas.comTelegram()) {
                try {
                    enviarDa(p, agora);
                } catch (RuntimeException e) {
                    log.warn("Agenda: falha ao montar os alertas da pessoa {} ({})", p.getId(), e.getClass().getSimpleName());
                }
            }
        } finally {
            enviando.unlock();
        }
    }

    void enviarDa(Pessoa p, LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate();
        for (ItemAgenda item : agenda.itensDa(p, hoje.minusDays(1), hoje.plusDays(DIAS_ANTES_DA_VACINA))) {
            for (Envio e : envios(item, agora)) enviar(p, e, agora);
        }
        enviados.deleteAllById(avisosDoCuidado.chavesLiberadas(p).stream()
                .map(chave -> new AlertaEnviado.Id(p.getId(), chave)).toList());
        for (Envio e : avisosDoCuidado.para(p, hoje)) enviar(p, e, agora);
    }

    private void enviar(Pessoa p, Envio e, LocalDateTime agora) {
        if (e.momento().isAfter(agora) || e.momento().isBefore(agora.minus(TOLERANCIA))) return;
        var id = new AlertaEnviado.Id(p.getId(), e.chave());
        if (enviados.existsById(id)) return;
        if (telegram.enviar(p.getTelegramChatId(), e.texto())) enviados.save(new AlertaEnviado(id, Instant.now(relogio)));
    }

    static List<Envio> envios(ItemAgenda item, LocalDateTime agora) {
        if (item.concluido()) return List.of();
        return switch (item.tipo()) {
            case COMPROMISSO, GOOGLE -> alertaVigente(item)
                    .map(vigente -> envio(item, item.alerta(), vigente, agora)).stream().toList();
            case CONTA, FATURA, CONSULTA -> List.of(envio(item, Alerta.NA_VESPERA, agora), envio(item, Alerta.NO_DIA, agora));
            case VACINA -> List.of(
                    new Envio(chave(item, DIAS_ANTES_DA_VACINA), item.data().minusDays(DIAS_ANTES_DA_VACINA).atTime(Alerta.MANHA),
                            texto(item, "Em " + DIAS_ANTES_DA_VACINA + " dias") + " (" + DIA.format(item.data()) + ")"),
                    envio(item, Alerta.NO_DIA, agora));
            case MESVERSARIO -> List.of(envio(item, Alerta.NO_DIA, agora));
            case FERIADO, CUIDADO -> List.of();
        };
    }

    private static Optional<Alerta> alertaVigente(ItemAgenda item) {
        if (item.marcadoEm() != null) return item.alerta().vigente(item.marcadoEm(), item.data(), item.hora());
        return Optional.of(item.alerta()).filter(alerta -> alerta != Alerta.NENHUM);
    }

    private static Envio envio(ItemAgenda item, Alerta alerta, LocalDateTime agora) {
        return envio(item, alerta, alerta, agora);
    }

    private static Envio envio(ItemAgenda item, Alerta escolhido, Alerta vigente, LocalDateTime agora) {
        LocalDateTime momento = vigente.momento(item.data(), item.hora()).orElseThrow();
        LocalDateTime saida = momento.isAfter(agora) ? momento : agora;
        boolean atrasado = saida.isAfter(momento.plus(ATRASO_QUE_MUDA_O_TEXTO));
        return new Envio(chave(item, escolhido), momento,
                atrasado ? textoAtrasado(item, saida) : texto(item, quando(item, vigente, saida)));
    }

    private static String chave(ItemAgenda item, Object aviso) {
        return item.chave() + ":" + item.data() + ":" + item.hora() + ":" + aviso;
    }

    private static String textoAtrasado(ItemAgenda item, LocalDateTime saida) {
        boolean jaPassou = item.hora() != null && saida.isAfter(item.data().atTime(item.hora()));
        return jaPassou ? texto(item, "Já passou") + " (aviso atrasado)" : texto(item, dia(item, saida));
    }

    private static String quando(ItemAgenda item, Alerta alerta, LocalDateTime saida) {
        return switch (alerta) {
            case NA_HORA -> "Agora";
            case UMA_HORA_ANTES -> "Daqui a 1 h";
            default -> dia(item, saida);
        };
    }

    private static String dia(ItemAgenda item, LocalDateTime saida) {
        return item.data().isAfter(saida.toLocalDate()) ? "Amanhã" : "Hoje";
    }

    static String texto(ItemAgenda item, String quando) {
        String hora = item.hora() != null ? " às " + HORA.format(item.hora()) : "";
        String local = item.local() != null ? " · " + item.local() : "";
        return switch (item.tipo()) {
            case COMPROMISSO -> "📅 " + quando + ": " + item.titulo() + hora + local;
            case CONTA -> "💸 " + quando + " vence: " + item.titulo() + valor(item.valor());
            case FATURA -> "💳 " + quando + " vence: " + item.titulo() + valor(item.valor());
            case CONSULTA -> "🩺 " + quando + ": " + item.titulo() + hora;
            case VACINA -> "💉 " + quando + ": " + item.titulo();
            case MESVERSARIO -> "🎂 " + quando + ": " + item.titulo();
            case GOOGLE -> "📆 " + quando + ": " + item.titulo() + hora + local;
            case FERIADO -> "🎉 " + quando + ": " + item.titulo();
            case CUIDADO -> "🚗 " + quando + ": " + item.titulo();
        };
    }

    static String valor(BigDecimal v) {
        return v == null ? "" : ", " + NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(v).replace(' ', ' ');
    }

    @Transactional
    @Scheduled(cron = "0 40 3 * * *", zone = "America/Sao_Paulo")
    public void limparAntigos() {
        try {
            enviados.apagarAntesDe(Instant.now(relogio).minus(Duration.ofDays(DIAS_GUARDANDO_ENVIADOS)),
                    AvisosDoCuidado.CHAVES_POR_QUILOMETRAGEM);
        } catch (DataAccessException e) {
            log.warn("Agenda: falha ao apagar os alertas antigos ({})", e.getClass().getSimpleName());
        }
    }
}

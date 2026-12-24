package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.agenda.Telegram;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.geracao.SaudeDoSolar.AlertaSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.SaudeSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.TipoAlertaSolar;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AvisoDoSolarNoTelegram {

    private static final String ICONE_URGENTE = "🔴";
    private static final String ICONE_ATENCAO = "⚠️";

    private final GeracaoService geracao;
    private final PessoaService pessoas;
    private final Telegram telegram;
    private final Set<TipoAlertaSolar> avisados = EnumSet.noneOf(TipoAlertaSolar.class);
    private LocalDateTime leituraNoAvisoSemDados;

    @Scheduled(cron = "${geracao.aviso-cron:0 */15 * * * *}", zone = "America/Sao_Paulo")
    public synchronized void avisar() {
        if (!telegram.disponivel()) return;
        SaudeSolar saude;
        try {
            saude = geracao.saude();
        } catch (ServicoIndisponivelException _) {
            return;
        }
        Set<TipoAlertaSolar> atuais = saude.alertas().stream().map(AlertaSolar::tipo).collect(Collectors.toSet());
        avisados.removeIf(tipo -> !atuais.contains(tipo) && (tipo != TipoAlertaSolar.SEM_DADOS || chegouLeituraNova(saude)));
        List<Pessoa> admins = pessoas.comTelegram().stream().filter(Pessoa::ehAdmin).toList();
        for (AlertaSolar alerta : saude.alertas()) {
            if (avisados.contains(alerta.tipo())) continue;
            if (!enviar(admins, texto(alerta))) continue;
            avisados.add(alerta.tipo());
            if (alerta.tipo() == TipoAlertaSolar.SEM_DADOS) leituraNoAvisoSemDados = saude.ultimaLeitura();
        }
    }

    private boolean chegouLeituraNova(SaudeSolar saude) {
        LocalDateTime ultima = saude.ultimaLeitura();
        return ultima != null && (leituraNoAvisoSemDados == null || ultima.isAfter(leituraNoAvisoSemDados));
    }

    private boolean enviar(List<Pessoa> admins, String texto) {
        boolean enviado = false;
        for (Pessoa p : admins) enviado |= telegram.enviar(p.getTelegramChatId(), texto);
        return enviado;
    }

    private static String texto(AlertaSolar alerta) {
        String icone = alerta.tipo().urgente() ? ICONE_URGENTE : ICONE_ATENCAO;
        return icone + " " + alerta.titulo() + "\n\n" + alerta.detalhe();
    }
}

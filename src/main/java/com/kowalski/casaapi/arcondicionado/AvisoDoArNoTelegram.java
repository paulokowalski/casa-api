package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.agenda.Telegram;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Alerta;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.TipoAlerta;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class AvisoDoArNoTelegram {

    private final ArCondicionadoService ar;
    private final PessoaService pessoas;
    private final Telegram telegram;
    private final Set<String> avisados = new HashSet<>();

    @Scheduled(cron = "${ar-condicionado.aviso-cron:30 */5 * * * *}", zone = "America/Sao_Paulo")
    public synchronized void avisar() {
        if (!telegram.disponivel()) return;
        List<Alerta> noMaximo;
        try {
            noMaximo = ar.agora().alertas().stream()
                    .filter(a -> a.tipo() == TipoAlerta.COMPRESSOR_NO_MAXIMO).toList();
        } catch (ServicoIndisponivelException e) {
            return;
        }
        avisados.retainAll(noMaximo.stream().map(Alerta::aparelho).toList());
        List<Pessoa> admins = pessoas.comTelegram().stream().filter(Pessoa::ehAdmin).toList();
        for (Alerta a : noMaximo) {
            if (avisados.contains(a.aparelho())) continue;
            String texto = "🔥 " + a.titulo() + "\n\n" + a.detalhe();
            boolean enviado = false;
            for (Pessoa p : admins) enviado |= telegram.enviar(p.getTelegramChatId(), texto);
            if (enviado) avisados.add(a.aparelho());
        }
    }
}

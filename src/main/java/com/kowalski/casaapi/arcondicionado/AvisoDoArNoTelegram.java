package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.agenda.Telegram;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Alerta;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Aparelho;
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
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class AvisoDoArNoTelegram {

    private static final Map<TipoAlerta, String> ICONES = Map.of(TipoAlerta.COMPRESSOR_NO_MAXIMO, "🔥",
            TipoAlerta.NAO_DESLIGOU, "⚠️", TipoAlerta.LIGADO_DEMAIS, "⏰");

    private record Aviso(TipoAlerta tipo, String aparelho) {

        static Aviso de(Alerta a) {
            return new Aviso(a.tipo(), a.aparelho());
        }
    }

    private final ArCondicionadoService ar;
    private final PessoaService pessoas;
    private final Telegram telegram;
    private final Set<Aviso> avisados = new HashSet<>();

    @Scheduled(cron = "${ar-condicionado.aviso-cron:30 */5 * * * *}", zone = "America/Sao_Paulo")
    public synchronized void avisar() {
        if (!telegram.disponivel()) return;
        Agora agora;
        try {
            agora = ar.agora();
        } catch (ServicoIndisponivelException e) {
            return;
        }
        List<Alerta> paraAvisar = agora.alertas().stream().filter(a -> ICONES.containsKey(a.tipo())).toList();
        Set<Aviso> emAberto = paraAvisar.stream().map(Aviso::de).collect(Collectors.toSet());
        agora.aparelhos().stream().filter(AvisoDoArNoTelegram::semNoticia)
                .forEach(a -> emAberto.add(new Aviso(TipoAlerta.LIGADO_DEMAIS, a.aparelho())));
        avisados.retainAll(emAberto);
        List<Pessoa> admins = pessoas.comTelegram().stream().filter(Pessoa::ehAdmin).toList();
        for (Alerta a : paraAvisar) {
            if (avisados.contains(Aviso.de(a))) continue;
            String texto = ICONES.get(a.tipo()) + " " + a.titulo() + "\n\n" + a.detalhe();
            boolean enviado = false;
            for (Pessoa p : admins) enviado |= telegram.enviar(p.getTelegramChatId(), texto);
            if (enviado) avisados.add(Aviso.de(a));
        }
    }

    private static boolean semNoticia(Aparelho a) {
        return a.desatualizado() || a.minutosSemConexao() > 0;
    }
}

package com.kowalski.casaapi.servidor;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

final class MontagemDoAgora {

    private MontagemDoAgora() {
    }

    static ServidorAgoraResponse montar(LocalDateTime agora, LeiturasDoSistema.Identificacao id, LeiturasDoSistema.Contadores antes,
                                        LeiturasDoSistema.Contadores atual, LeiturasDoSistema.Instantaneo inst) {
        double seg = atual.segundosDesde(antes);

        List<ServidorAgoraResponse.Nucleo> nucleos = new ArrayList<>();
        for (int i = 0; i < atual.nucleos().size() && i < antes.nucleos().size(); i++) {
            Long mhz = i < inst.frequenciasMhz().size() ? inst.frequenciasMhz().get(i) : null;
            nucleos.add(new ServidorAgoraResponse.Nucleo(i, arredondar(atual.nucleos().get(i).usoPct(antes.nucleos().get(i))), mhz));
        }

        List<ServidorAgoraResponse.Rede> rede = new ArrayList<>();
        atual.rede().forEach((nome, t) -> {
            LeiturasDoSistema.Trafego a = antes.rede().get(nome);
            if (a == null) return;
            rede.add(new ServidorAgoraResponse.Rede(nome,
                    Math.round(Math.max(t.recebidos() - a.recebidos(), 0) / seg),
                    Math.round(Math.max(t.enviados() - a.enviados(), 0) / seg)));
        });

        return new ServidorAgoraResponse(
                agora.truncatedTo(ChronoUnit.SECONDS), id.host(), id.modelo(), id.kernel(), inst.uptimeSegundos(),
                new ServidorAgoraResponse.Cpu(arredondar(atual.cpu().usoPct(antes.cpu())),
                        arredondar(atual.cpu().iowaitPct(antes.cpu())), nucleos),
                new ServidorAgoraResponse.Carga(inst.load1(), inst.load5(), inst.load15(), inst.processos()),
                new ServidorAgoraResponse.Memoria(inst.memTotal(), inst.memUsada(), arredondar(inst.memPct()),
                        inst.swapTotal(), inst.swapUsada(), arredondar(inst.swapPct())),
                inst.temperaturas().stream().map(t -> new ServidorAgoraResponse.Temperatura(t.sensor(), t.celsius())).toList(),
                inst.temperaturaMax(),
                inst.discos().stream().map(d -> new ServidorDiscoResponse(d.nome(), d.caminho(), d.total(), d.usado(),
                        arredondar(d.pct()), d.modelo(), d.tipo(), d.temperatura(), d.estadoTemperatura(), null, null,
                        ServidorSaudeDiscoResponse.de(d.saude(), d.temperatura()).orElse(null))).toList(),
                rede,
                new ServidorAgoraResponse.DiscoIo(
                        Math.round(Math.max(atual.discoLidos() - antes.discoLidos(), 0) / seg),
                        Math.round(Math.max(atual.discoEscritos() - antes.discoEscritos(), 0) / seg)),
                new ServidorAgoraResponse.Pressao(inst.pressao().cpu(), inst.pressao().memoria(), inst.pressao().memoriaTotal(),
                        inst.pressao().io(), inst.pressao().ioTotal()),
                inst.gpuPct(),
                inst.clusters().stream().map(c -> new ServidorAgoraResponse.Cluster(c.nome(), c.nucleos(), c.atualMhz(),
                        c.maxMhz(), c.limiteMhz(), arredondar(c.limitePct()))).toList(),
                arredondar(inst.cpuLimitePct()),
                atual.atividadeDiscos(antes).stream().map(d -> new ServidorAgoraResponse.DiscoAtividade(d.disco(),
                        arredondar(d.ocupacaoPct()), arredondar(d.latenciaMs()))).toList(),
                arredondar(atual.latenciaDiscosMs(antes)),
                atual.redeErrosDesde(antes),
                inst.discosForaDoAr().stream().map(d -> new ServidorAgoraResponse.DiscoForaDoAr(d.nome(), d.caminho())).toList(),
                inst.discosConferidos());
    }

    private static double arredondar(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static Double arredondar(Double v) {
        return v == null ? null : arredondar(v.doubleValue());
    }
}

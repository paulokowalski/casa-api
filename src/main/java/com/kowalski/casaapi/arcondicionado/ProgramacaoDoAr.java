package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Aparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.monitor.MonitorProperties;
import com.kowalski.casaapi.config.monitor.TabelasDoMonitor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ProgramacaoDoAr {

    private static final Set<Integer> HORAS_PARA_DESLIGAR = Set.of(1, 2, 4, 8);
    private static final Set<Integer> LIMITES_LIGADO = Set.of(4, 6, 8, 10, 12, 16, 20);

    private final ProgramacaoDoArRepository repository;
    private final ArCondicionadoService ar;
    private final ControleDoAr controle;
    private final MonitorProperties props;
    private final Clock relogio;
    private final TabelasDoMonitor tabelas;

    public ProgramacaoDoAr(ProgramacaoDoArRepository repository, ArCondicionadoService ar, ControleDoAr controle,
                           MonitorProperties props, Clock relogio) {
        this.repository = repository;
        this.ar = ar;
        this.controle = controle;
        this.props = props;
        this.relogio = relogio;
        this.tabelas = new TabelasDoMonitor("programação do ar-condicionado", repository::criarTabela);
    }

    public void desligarEm(String aparelho, Integer horas) {
        if (horas == null) {
            tabelas.executar(() -> repository.programar(aparelho, null));
            return;
        }
        if (!props.habilitado()) {
            throw new ServicoIndisponivelException(
                    "Desligamento programado fora do ar: o monitoramento está desligado (MONITOR_HABILITADO)", null);
        }
        Regra.exigir(HORAS_PARA_DESLIGAR.contains(horas), "Escolha desligar em 1, 2, 4 ou 8 horas");
        boolean ligado = ar.agora().aparelhos().stream().anyMatch(a -> a.aparelho().equals(aparelho) && a.ligado());
        Regra.exigir(ligado, "Só dá para programar com o ar ligado");
        LocalDateTime em = LocalDateTime.now(relogio).truncatedTo(ChronoUnit.MINUTES).plusHours(horas);
        tabelas.executar(() -> repository.programar(aparelho, em));
    }

    public void limiteLigado(String aparelho, Integer horas) {
        Regra.exigir(horas == null || LIMITES_LIGADO.contains(horas), "Escolha um limite de 4, 6, 8, 10, 12, 16 ou 20 horas");
        tabelas.executar(() -> repository.definirLimite(aparelho, horas));
    }

    @Scheduled(cron = "${ar-condicionado.desligar-cron:5 * * * * *}", zone = "America/Sao_Paulo")
    public synchronized void verificar() {
        if (!props.habilitado()) return;
        List<Programacao> programadas = programadas();
        if (programadas.isEmpty()) return;
        Map<String, String> modos = modosAgora();
        for (Programacao p : programadas) darOPasso(p, modos.get(p.aparelho()));
    }

    private List<Programacao> programadas() {
        try {
            return tabelas.consultar(repository::todas).stream().filter(p -> p.desligarEm() != null).toList();
        } catch (ServicoIndisponivelException e) {
            log.warn("Ar-condicionado: não deu para ler os desligamentos programados: {}", e.getMessage());
            return List.of();
        }
    }

    private Map<String, String> modosAgora() {
        try {
            return ar.agora().aparelhos().stream().collect(Collectors.toMap(Aparelho::aparelho, Aparelho::modo));
        } catch (ServicoIndisponivelException e) {
            log.warn("Ar-condicionado: sem leituras para conferir os desligamentos programados: {}", e.getMessage());
            return Map.of();
        }
    }

    private void darOPasso(Programacao p, String modo) {
        LocalDateTime agora = LocalDateTime.now(relogio);
        try {
            switch (p.passo(modo, agora)) {
                case ESPERAR -> { }
                case DESLIGAR -> desligar(p, agora);
                case DESISTIR -> tabelas.executar(() -> repository.desistir(p));
                case ESQUECER -> tabelas.executar(() -> repository.esquecer(p));
            }
        } catch (RegraDeNegocioException | ServicoIndisponivelException e) {
            log.warn("Ar-condicionado: falha no desligamento programado de {}: {}", p.aparelho(), e.getMessage());
        }
    }

    private void desligar(Programacao p, LocalDateTime agora) {
        boolean continuaProgramado = tabelas.consultar(() -> repository.confirmarTentativa(p, agora));
        if (!continuaProgramado) return;
        controle.enviar(new Comando(p.aparelho(), Comando.Acao.DESLIGAR, null, null));
    }
}

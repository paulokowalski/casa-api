package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.monitor.MonitorProperties;
import com.kowalski.casaapi.config.monitor.TabelasDoMonitor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Service
public class ServidorService {

    static final int MAX_DIAS_CONSULTA = 366;
    private static final long MEIO_SEGUNDO = 500;
    private static final int MINUTOS_ENTRE_DISCOS = 5;
    private static final int DIAS_DA_PREVISAO = 30;

    private final LeitorSistema leitor;
    private final LeitorHost leitorHost;
    private final ServidorRepository repository;
    private final HostRepository hostRepository;
    private final EventosHost.Estado estadoHost = new EventosHost.Estado();
    private final ReentrantLock coletando = new ReentrantLock();
    private static final int MAX_EVENTOS_DIA = 500;
    private final MonitorProperties props;
    private final Clock relogio;

    private volatile LeiturasDoSistema.Contadores anterior;
    private final TabelasDoMonitor tabelas;
    private volatile LocalDateTime ultimaGravacaoDiscos;

    public ServidorService(LeitorSistema leitor, LeitorHost leitorHost,
                          ServidorRepository repository, HostRepository hostRepository, MonitorProperties props,
                          Clock relogio) {
        this.leitor = leitor;
        this.leitorHost = leitorHost;
        this.repository = repository;
        this.hostRepository = hostRepository;
        this.tabelas = new TabelasDoMonitor("servidor", () -> {
            repository.criarTabelas();
            hostRepository.criarTabelas();
        });
        this.props = props;
        this.relogio = relogio;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        if (!props.habilitado()) {
            log.info("Monitoramento do servidor desligado (monitor.habilitado=false)");
            return;
        }
        try {
            anterior = leitor.contadores();
        } catch (RuntimeException e) {
            log.warn("Monitoramento: não foi possível ler o sistema: {}", e.getMessage());
        }
        tabelas.preparar();
    }

    @Scheduled(cron = "${monitor.coleta-cron:0 * * * * *}")
    public void coletar() {
        if (!props.habilitado()) return;
        if (!coletando.tryLock()) {
            log.warn("Monitoramento: a coleta anterior ainda não terminou; esta rodada foi pulada");
            return;
        }
        try {
            LocalDateTime agora = LocalDateTime.now(relogio).truncatedTo(ChronoUnit.MINUTES);
            coletarServidor(agora);
            coletarHost(agora);
        } finally {
            coletando.unlock();
        }
    }

    private void coletarHost(LocalDateTime agora) {
        if (!tabelas.preparar()) return;
        try {
            List<EventosHost.Evento> eventos = new ArrayList<>();
            leitor.bootEpoch().ifPresent(boot -> eventos.add(EventosHost.boot(boot)));
            leitorHost.ler().filter(host -> !LeitorHost.desatualizado(host, relogio.instant())).ifPresent(host -> {
                hostRepository.inserirHost(AmostraHost.de(agora, host));
                eventos.addAll(EventosHost.calcular(agora, host, estadoHost));
            });
            int novos = hostRepository.inserirEventos(eventos);
            if (novos > 0) log.info("Monitoramento: {} evento(s) novo(s) do host", novos);
        } catch (RuntimeException e) {
            log.warn("Monitoramento: falha na coleta do host das {}: {}", agora.toLocalTime(), e.getMessage());
        }
    }

    public Map<String, Object> host() {
        if (!leitorHost.habilitado()) {
            throw new ServicoIndisponivelException("Status do host desligado (MONITOR_HOST_ARQUIVO vazio)", null);
        }
        return leitorHost.lerParaTela().orElseThrow(
                () -> new ServicoIndisponivelException("Status do host indisponível (timer casa-monitor-host parado?)", null));
    }

    public int registrarEventos(List<EventosHost.Evento> eventos) {
        return hostRepository.inserirEventos(eventos);
    }

    public List<ServidorEventoResponse> eventos(LocalDate de, LocalDate ate) {
        exigirPeriodo(de, ate);
        return tabelas.consultar(() -> hostRepository.eventos(de.atStartOfDay(), ate.plusDays(1).atStartOfDay(), MAX_EVENTOS_DIA));
    }

    private void coletarServidor(LocalDateTime agora) {
        try {
            LeiturasDoSistema.Contadores atual = leitor.contadores();
            LeiturasDoSistema.Contadores antes = anterior;
            anterior = atual;
            if (antes == null) return;

            LeiturasDoSistema.Instantaneo inst = leitor.instantaneo();
            if (!tabelas.preparar()) return;
            repository.inserir(Amostra.de(agora, antes, atual, inst));
            if (ultimaGravacaoDiscos == null || !agora.isBefore(ultimaGravacaoDiscos.plusMinutes(MINUTOS_ENTRE_DISCOS))) {
                repository.inserirDiscos(agora, inst.discos());
                ultimaGravacaoDiscos = agora;
            }
        } catch (RuntimeException e) {
            log.warn("Monitoramento: falha na coleta das {}: {}", agora.toLocalTime(), e.getMessage());
        }
    }

    @Scheduled(cron = "0 15 3 * * *")
    public void limparAntigas() {
        if (!props.habilitado() || !tabelas.preparar()) return;
        try {
            int apagadas = repository.apagarAntesDe(LocalDate.now(relogio).minusDays(props.retencaoDias()).atStartOfDay());
            if (apagadas > 0) log.info("Monitoramento: {} amostras com mais de {} dias apagadas", apagadas, props.retencaoDias());
            hostRepository.apagarHostAntesDe(LocalDate.now(relogio).minusDays(props.retencaoDias()).atStartOfDay());
        } catch (DataAccessException e) {
            log.warn("Monitoramento: falha ao apagar amostras antigas: {}", e.getMessage());
        }
    }

    public ServidorAgoraResponse agora() {
        try {
            LeiturasDoSistema.Contadores antes = leitor.contadores();
            Thread.sleep(MEIO_SEGUNDO);
            LeiturasDoSistema.Contadores atual = leitor.contadores();
            LeiturasDoSistema.Instantaneo inst = leitor.instantaneo();
            LeiturasDoSistema.Identificacao id = leitor.identificacao();
            return MontagemDoAgora.montar(LocalDateTime.now(relogio), id, antes, atual, inst);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicoIndisponivelException("Leitura do servidor interrompida", e);
        } catch (RuntimeException e) {
            throw new ServicoIndisponivelException("Não foi possível ler as métricas do servidor", e);
        }
    }

    public ServidorDiaResponse dia(LocalDate data) {
        LocalDateTime de = data.atStartOfDay();
        LocalDateTime ate = data.plusDays(1).atStartOfDay();
        return tabelas.consultar(() -> new ServidorDiaResponse(data, repository.resumo(de, ate), repository.serie(de, ate),
                repository.discos(de, ate), repository.serieDiscos(de, ate), hostRepository.resumoHost(de, ate).orElse(null), hostRepository.serieHost(de, ate),
                hostRepository.eventos(de, ate, MAX_EVENTOS_DIA)));
    }

    public List<ServidorResumoDiaResponse> dias(LocalDate de, LocalDate ate) {
        exigirPeriodo(de, ate);
        LocalDateTime inicio = de.atStartOfDay();
        LocalDateTime fim = ate.plusDays(1).atStartOfDay();
        return tabelas.consultar(() -> repository.porDia(inicio, fim, hostRepository.resumoHostPorDia(inicio, fim)));
    }

    public List<ServidorPrevisaoDiscoResponse> previsaoDosDiscos() {
        LocalDate hoje = LocalDate.now(relogio);
        return PrevisaoDosDiscos.calcular(tabelas.consultar(() ->
                repository.usoDosDiscosPorDia(hoje.minusDays(DIAS_DA_PREVISAO - 1L).atStartOfDay())), hoje);
    }

    private static void exigirPeriodo(LocalDate de, LocalDate ate) {
        Regra.exigir(!de.isAfter(ate), "A data inicial deve ser anterior ou igual à final");
        Regra.exigir(ChronoUnit.DAYS.between(de, ate) < MAX_DIAS_CONSULTA,
                "Consulte no máximo " + MAX_DIAS_CONSULTA + " dias por vez");
    }
}

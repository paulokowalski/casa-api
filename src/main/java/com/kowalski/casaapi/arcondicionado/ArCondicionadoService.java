package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Aparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ComSol;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Dia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.DiaDoAparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Envio;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Horas;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ResumoDia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ConsumoDaHora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ContagemHora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ReferenciaHistorica;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.monitor.MonitorProperties;
import com.kowalski.casaapi.config.monitor.TabelasDoMonitor;
import com.kowalski.casaapi.geracao.GeracaoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ArCondicionadoService {

    static final int MAX_DIAS_CONSULTA = 366;
    static final int TAMANHO_NOME = 100;
    private static final double TEMPERATURA_MINIMA = -40;
    private static final double TEMPERATURA_MAXIMA = 80;
    private static final double POTENCIA_MAXIMA = 20_000;
    private static final int DIAS_DE_HISTORICO = 30;

    private record Regua(LocalDate dia, int versao, Map<String, Double> nominais, Map<String, Double> referencias) {
    }

    private volatile Regua regua;
    private final AtomicInteger versaoDaRegua = new AtomicInteger();

    private final ArCondicionadoRepository repository;
    private final ProgramacaoDoArRepository programacoes;
    private final GeracaoService geracao;
    private final MonitorProperties props;
    private final Clock relogio;
    private final TabelasDoMonitor tabelas;

    public ArCondicionadoService(ArCondicionadoRepository repository, ProgramacaoDoArRepository programacoes,
                                 GeracaoService geracao, MonitorProperties props, Clock relogio) {
        this.repository = repository;
        this.programacoes = programacoes;
        this.geracao = geracao;
        this.tabelas = new TabelasDoMonitor("ar-condicionado", () -> {
            repository.criarTabela();
            programacoes.criarTabela();
        });
        this.props = props;
        this.relogio = relogio;
    }

    public void registrar(Envio envio) {
        List<Leitura> leituras = envio.aparelhos().stream().map(ArCondicionadoService::validada).toList();
        LocalDateTime agora = LocalDateTime.now(relogio);
        tabelas.executar(() -> {
            for (Leitura l : leituras) {
                repository.gravar(agora.truncatedTo(ChronoUnit.MINUTES), agora.truncatedTo(ChronoUnit.SECONDS), l,
                        Esforco.de(l.modo(), l.ajustado(), l.ambiente(), l.potencia(), regua().referencias().get(l.aparelho())));
            }
        });
    }

    public void definirPotenciaNominal(String aparelho, Double watts) {
        tabelas.executar(() -> repository.definirPotenciaNominal(aparelho, watts));
        versaoDaRegua.incrementAndGet();
    }

    private Regua regua() {
        LocalDate hoje = LocalDate.now(relogio);
        int versao = versaoDaRegua.get();
        Regua atual = regua;
        if (atual != null && atual.dia().equals(hoje) && atual.versao() == versao) return atual;
        Map<String, Double> nominais = repository.potenciasNominais();
        Map<String, ReferenciaHistorica> historico = new HashMap<>();
        repository.referencias(hoje.minusDays(DIAS_DE_HISTORICO).atStartOfDay()).forEach(h -> historico.put(h.aparelho(), h));
        Map<String, Double> referencias = new HashMap<>();
        Set<String> aparelhos = new HashSet<>(nominais.keySet());
        aparelhos.addAll(historico.keySet());
        for (String a : aparelhos) {
            ReferenciaHistorica h = historico.get(a);
            Double r = AnaliseDoAr.referencia(h == null ? null : h.potencia(), h == null ? 0 : h.minutos(), nominais.get(a));
            if (r != null) referencias.put(a, r);
        }
        Regua nova = new Regua(hoje, versao, nominais, referencias);
        regua = nova;
        return nova;
    }

    public Agora agora() {
        LocalDateTime agora = LocalDateTime.now(relogio);
        LocalDateTime de = agora.toLocalDate().minusDays(1).atStartOfDay();
        LocalDateTime ate = agora.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1);
        return tabelas.consultar(() -> {
            List<Minuto> minutos = repository.minutos(de, ate);
            if (minutos.isEmpty()) {
                throw new ServicoIndisponivelException(
                        "Nenhuma leitura do ar-condicionado ainda (o Home Assistant envia a cada minuto)", null);
            }
            Regua r = regua();
            Map<String, Programacao> programadas = programacoes.todas().stream()
                    .collect(Collectors.toMap(Programacao::aparelho, Function.identity()));
            List<Aparelho> aparelhos = AnaliseDoAr.aparelhos(minutos, agora).stream()
                    .map(a -> a.comRegua(r.nominais().get(a.aparelho()), r.referencias().get(a.aparelho())))
                    .map(a -> programadas.containsKey(a.aparelho()) ? a.comProgramacao(programadas.get(a.aparelho())) : a)
                    .toList();
            return new Agora(aparelhos, AnaliseDoAr.alertas(aparelhos, agora));
        });
    }

    public Dia dia(LocalDate data) {
        return tabelas.consultar(() -> {
            List<Minuto> minutos = repository.minutos(data.atStartOfDay(), data.plusDays(1).atStartOfDay());
            List<DiaDoAparelho> aparelhos = AnaliseDoAr.porAparelho(minutos).values().stream()
                    .flatMap(m -> AnaliseDoAr.dia(data, m).stream())
                    .sorted(Comparator.comparing(d -> d.resumo().nome()))
                    .toList();
            return new Dia(data, aparelhos);
        });
    }

    public List<ResumoDia> dias(LocalDate de, LocalDate ate) {
        validarIntervalo(de, ate);
        return tabelas.consultar(() -> repository.porDia(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
    }

    public List<Horas> horas(LocalDate de, LocalDate ate) {
        validarIntervalo(de, ate);
        return tabelas.consultar(() -> horas(repository.porHora(de.atStartOfDay(), ate.plusDays(1).atStartOfDay())));
    }

    public List<ComSol> sol(LocalDate de, LocalDate ate) {
        validarIntervalo(de, ate);
        List<ConsumoDaHora> consumos = tabelas.consultar(
                () -> repository.kwhPorHora(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
        return ConsumoComSol.calcular(consumos, geracao.potenciaPorHora(de, ate));
    }

    @Scheduled(cron = "0 35 3 * * *")
    public void limparAntigas() {
        if (!props.habilitado() || !tabelas.preparar()) return;
        try {
            repository.apagarAntesDe(LocalDate.now(relogio).minusDays(props.retencaoDias()).atStartOfDay());
        } catch (DataAccessException e) {
            log.warn("Monitoramento: falha ao apagar leituras antigas do ar-condicionado: {}", e.getMessage());
        }
    }

    private static List<Horas> horas(List<ContagemHora> contagens) {
        Map<String, Integer[]> percentuais = new LinkedHashMap<>();
        Map<String, String> nomes = new LinkedHashMap<>();
        for (ContagemHora c : contagens) {
            percentuais.computeIfAbsent(c.aparelho(), _ -> new Integer[24])[c.hora()] =
                    c.minutos() == 0 ? null : (int) Math.round(100.0 * c.ligado() / c.minutos());
            nomes.put(c.aparelho(), c.nome() == null ? c.aparelho() : c.nome());
        }
        return percentuais.entrySet().stream()
                .map(e -> new Horas(e.getKey(), nomes.get(e.getKey()), Arrays.asList(e.getValue())))
                .sorted(Comparator.comparing(Horas::nome))
                .toList();
    }

    private static Leitura validada(Leitura l) {
        Regra.exigir(Esforco.MODOS.contains(l.modo()), "modo deve ser um de " + Esforco.MODOS);
        return new Leitura(l.aparelho(), nome(l.nome()).orElse(null), l.modo(), temperatura(l.ajustado()), temperatura(l.ambiente()),
                percentual(l.filtro()), potencia(l.potencia()));
    }

    private static Optional<String> nome(String nome) {
        if (nome == null || nome.isBlank()) return Optional.empty();
        String limpo = nome.strip();
        return Optional.of(limpo.length() > TAMANHO_NOME ? limpo.substring(0, TAMANHO_NOME) : limpo);
    }

    private static Double temperatura(Double v) {
        return v == null || !Double.isFinite(v) || v < TEMPERATURA_MINIMA || v > TEMPERATURA_MAXIMA
                ? null : Math.round(v * 10) / 10.0;
    }

    private static Double percentual(Double v) {
        return v == null || !Double.isFinite(v) || v < 0 || v > 100 ? null : Math.round(v * 10) / 10.0;
    }

    private static Double potencia(Double v) {
        return v == null || !Double.isFinite(v) || v < 0 || v > POTENCIA_MAXIMA ? null : Math.round(v * 10) / 10.0;
    }

    private static void validarIntervalo(LocalDate de, LocalDate ate) {
        Regra.exigir(!de.isAfter(ate), "A data inicial deve ser anterior ou igual à final");
        Regra.exigir(ChronoUnit.DAYS.between(de, ate) < MAX_DIAS_CONSULTA,
                "Consulte no máximo " + MAX_DIAS_CONSULTA + " dias por vez");
    }
}

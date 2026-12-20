package com.kowalski.casaapi.servidor;

import com.kowalski.casaapi.config.monitor.MonitorConfig;
import com.kowalski.casaapi.servidor.ServidorEstatisticasResponse.Faixa;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

import static com.kowalski.casaapi.servidor.ConsultasDoServidor.TABELA_AMOSTRA;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.TABELA_DISCO;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.COLUNAS_TEMPERATURA_DISCO;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.COLUNAS_SISTEMA;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.SERIE_DISCOS;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.INSERIR;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.AGREGADOS;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.SERIE;
import static com.kowalski.casaapi.servidor.ConsultasDoServidor.DISCOS_DO_DIA;

@Repository
public class ServidorRepository {

    private final JdbcTemplate jdbc;

    public ServidorRepository(@Qualifier(MonitorConfig.MONITOR) DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public void criarTabelas() {
        jdbc.execute(TABELA_AMOSTRA);
        jdbc.execute(COLUNAS_SISTEMA);
        jdbc.execute(TABELA_DISCO);
        jdbc.execute(COLUNAS_TEMPERATURA_DISCO);
        // histórico dos containers, que saiu junto com a aba Containers: nada mais lê nem apaga essa tabela
        jdbc.execute("DROP TABLE IF EXISTS amostra_container");
    }

    public void inserir(Amostra a) {
        jdbc.update(INSERIR, a.coletadoEm(), a.intervaloSeg(), a.cpuPct(), a.iowaitPct(), a.load1(), a.load5(),
                a.load15(), a.processos(), a.memTotal(), a.memUsada(), a.memPct(), a.swapTotal(), a.swapUsada(),
                a.swapPct(), a.tempMax(), a.tempSoc(), a.tempCpu(), a.tempGpu(), a.redeRxBps(), a.redeTxBps(),
                a.discoLeituraBps(), a.discoEscritaBps(), a.psiCpu(), a.psiMemoria(), a.psiIo(), a.gpuPct(),
                a.cpuLimitePct(), a.discoLatenciaMs(), a.discoOcupacaoPct(), a.redeErros());
    }

    public void inserirDiscos(LocalDateTime coletadoEm, List<LeiturasDoSistema.EspacoDisco> discos) {
        if (discos.isEmpty()) return;
        jdbc.batchUpdate("""
                        INSERT INTO amostra_disco (coletado_em, nome, caminho, total, usado, pct, modelo, tipo, temperatura, estado)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                discos.stream().map(d -> new Object[]{coletadoEm, d.nome(), d.caminho(), d.total(), d.usado(), d.pct(),
                        ColunasDoMonitor.corte(d.modelo(), 120), ColunasDoMonitor.corte(d.tipo(), 10), d.temperatura(), ColunasDoMonitor.corte(d.estadoTemperatura(), 12)}).toList());
    }

    public ServidorEstatisticasResponse resumo(LocalDateTime de, LocalDateTime ate) {
        ServidorEstatisticasResponse r = jdbc.queryForObject(
                "SELECT " + AGREGADOS + " FROM amostra_servidor WHERE coletado_em >= ? AND coletado_em < ?",
                (rs, _) -> estatisticas(rs), de, ate);
        return r.comDiscoTemperaturaMax(temperaturaMaxDiscosPorDia(de, ate).values().stream()
                .max(Double::compare).orElse(null));
    }

    public List<ServidorDiaResponse.Ponto> serie(LocalDateTime de, LocalDateTime ate) {
        return jdbc.query(SERIE, (rs, _) -> {
            int minuto = rs.getInt("minuto");
            return new ServidorDiaResponse.Ponto(
                    "%02d:%02d".formatted(minuto / 60, minuto % 60),
                    rs.getDouble("cpu"), rs.getDouble("cpu_max"), rs.getDouble("mem"), rs.getDouble("swap"),
                    ColunasDoMonitor.numero(rs, "temp"), ColunasDoMonitor.numero(rs, "temp_max"), rs.getDouble("carga"), rs.getDouble("iowait"),
                    rs.getDouble("rx"), rs.getDouble("tx"), rs.getDouble("leitura"), rs.getDouble("escrita"),
                    ColunasDoMonitor.numero(rs, "psi_cpu"), ColunasDoMonitor.numero(rs, "psi_mem"), ColunasDoMonitor.numero(rs, "psi_io"), ColunasDoMonitor.numero(rs, "gpu"),
                    ColunasDoMonitor.numero(rs, "cpu_limite"), ColunasDoMonitor.numero(rs, "lat"), ColunasDoMonitor.numero(rs, "lat_max"), ColunasDoMonitor.numero(rs, "ocup"),
                    ColunasDoMonitor.inteiro(rs, "rede_erros"));
        }, de, ate);
    }

    public List<ServidorDiscoResponse> discos(LocalDateTime de, LocalDateTime ate) {
        return jdbc.query(DISCOS_DO_DIA, (rs, _) -> new ServidorDiscoResponse(rs.getString("nome"), rs.getString("caminho"),
                rs.getLong("total"), rs.getLong("usado"), rs.getDouble("pct"), rs.getString("modelo"), rs.getString("tipo"),
                ColunasDoMonitor.numero(rs, "temperatura"), rs.getString("estado"), ColunasDoMonitor.numero(rs, "temp_med"), ColunasDoMonitor.numero(rs, "temp_max"), null), de, ate);
    }

    public List<ServidorDiaResponse.SerieDisco> serieDiscos(LocalDateTime de, LocalDateTime ate) {
        Map<String, List<ServidorDiaResponse.PontoDisco>> porNome = new LinkedHashMap<>();
        jdbc.query(SERIE_DISCOS, rs -> {
            int minuto = rs.getInt("minuto");
            porNome.computeIfAbsent(rs.getString("nome"), n -> new ArrayList<>())
                    .add(new ServidorDiaResponse.PontoDisco("%02d:%02d".formatted(minuto / 60, minuto % 60),
                            ColunasDoMonitor.numero(rs, "temperatura")));
        }, de, ate);
        return porNome.entrySet().stream().map(e -> new ServidorDiaResponse.SerieDisco(e.getKey(), e.getValue())).toList();
    }

    public Map<LocalDate, Double> temperaturaMaxDiscosPorDia(LocalDateTime de, LocalDateTime ate) {
        Map<LocalDate, Double> porDia = new LinkedHashMap<>();
        jdbc.query("SELECT DATE(coletado_em) AS dia, MAX(temperatura) AS t FROM amostra_disco"
                        + " WHERE coletado_em >= ? AND coletado_em < ? GROUP BY DATE(coletado_em)",
                rs -> {
                    Double t = ColunasDoMonitor.numero(rs, "t");
                    if (t != null) porDia.put(rs.getObject("dia", LocalDate.class), t);
                }, de, ate);
        return porDia;
    }

    public List<ServidorResumoDiaResponse> porDia(LocalDateTime inicio, LocalDateTime fim,
                                                  Map<LocalDate, ServidorHostDiaResponse.Resumo> hosts) {
        Map<LocalDate, Double> discos = temperaturaMaxDiscosPorDia(inicio, fim);
        return jdbc.query("SELECT DATE(coletado_em) AS dia, " + AGREGADOS
                        + " FROM amostra_servidor WHERE coletado_em >= ? AND coletado_em < ?"
                        + " GROUP BY DATE(coletado_em) ORDER BY dia DESC",
                (rs, _) -> {
                    LocalDate dia = rs.getObject("dia", LocalDate.class);
                    return new ServidorResumoDiaResponse(dia, estatisticas(rs).comDiscoTemperaturaMax(discos.get(dia)),
                            hosts.get(dia));
                }, inicio, fim);
    }

    public int apagarAntesDe(LocalDateTime limite) {
        return jdbc.update("DELETE FROM amostra_servidor WHERE coletado_em < ?", limite)
                + jdbc.update("DELETE FROM amostra_disco WHERE coletado_em < ?", limite);
    }

    private static ServidorEstatisticasResponse estatisticas(ResultSet rs) throws SQLException {
        return new ServidorEstatisticasResponse(
                rs.getLong("amostras"),
                new Faixa(ColunasDoMonitor.numero(rs, "cpu_min"), ColunasDoMonitor.numero(rs, "cpu_med"), ColunasDoMonitor.numero(rs, "cpu_max")),
                new Faixa(ColunasDoMonitor.numero(rs, "mem_min"), ColunasDoMonitor.numero(rs, "mem_med"), ColunasDoMonitor.numero(rs, "mem_max")),
                new Faixa(ColunasDoMonitor.numero(rs, "temp_min"), ColunasDoMonitor.numero(rs, "temp_med"), ColunasDoMonitor.numero(rs, "temp_maxima")),
                new Faixa(ColunasDoMonitor.numero(rs, "load_min"), ColunasDoMonitor.numero(rs, "load_med"), ColunasDoMonitor.numero(rs, "load_max")),
                ColunasDoMonitor.numero(rs, "swap_max"), ColunasDoMonitor.numero(rs, "iowait_med"),
                ColunasDoMonitor.inteiro(rs, "rede_rx"), ColunasDoMonitor.inteiro(rs, "rede_tx"), ColunasDoMonitor.inteiro(rs, "disco_lido"), ColunasDoMonitor.inteiro(rs, "disco_escrito"),
                null,
                new Faixa(null, ColunasDoMonitor.numero(rs, "psi_cpu_med"), ColunasDoMonitor.numero(rs, "psi_cpu_max")),
                new Faixa(null, ColunasDoMonitor.numero(rs, "psi_mem_med"), ColunasDoMonitor.numero(rs, "psi_mem_max")),
                new Faixa(null, ColunasDoMonitor.numero(rs, "psi_io_med"), ColunasDoMonitor.numero(rs, "psi_io_max")),
                new Faixa(null, ColunasDoMonitor.numero(rs, "gpu_med"), ColunasDoMonitor.numero(rs, "gpu_max")),
                ColunasDoMonitor.numero(rs, "cpu_limite_min"), ColunasDoMonitor.inteiro(rs, "minutos_limitada"),
                new Faixa(null, ColunasDoMonitor.numero(rs, "lat_med"), ColunasDoMonitor.numero(rs, "lat_max")),
                ColunasDoMonitor.numero(rs, "ocup_max"), ColunasDoMonitor.inteiro(rs, "rede_erros"));
    }

}

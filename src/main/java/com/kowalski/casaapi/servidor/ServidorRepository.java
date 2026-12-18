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

@Repository
public class ServidorRepository {

    private static final String TABELA_AMOSTRA = """
            CREATE TABLE IF NOT EXISTS amostra_servidor (
                id                BIGINT AUTO_INCREMENT PRIMARY KEY,
                coletado_em       DATETIME NOT NULL,
                intervalo_seg     INT      NOT NULL,
                cpu_pct           DOUBLE   NOT NULL,
                iowait_pct        DOUBLE   NOT NULL,
                load1             DOUBLE   NOT NULL,
                load5             DOUBLE   NOT NULL,
                load15            DOUBLE   NOT NULL,
                processos         INT      NOT NULL,
                mem_total         BIGINT   NOT NULL,
                mem_usada         BIGINT   NOT NULL,
                mem_pct           DOUBLE   NOT NULL,
                swap_total        BIGINT   NOT NULL,
                swap_usada        BIGINT   NOT NULL,
                swap_pct          DOUBLE   NOT NULL,
                temp_max          DOUBLE   NULL,
                temp_soc          DOUBLE   NULL,
                temp_cpu          DOUBLE   NULL,
                temp_gpu          DOUBLE   NULL,
                rede_rx_bps       DOUBLE   NOT NULL,
                rede_tx_bps       DOUBLE   NOT NULL,
                disco_leitura_bps DOUBLE   NOT NULL,
                disco_escrita_bps DOUBLE   NOT NULL,
                KEY ix_amostra_servidor_coletado (coletado_em)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    private static final String TABELA_DISCO = """
            CREATE TABLE IF NOT EXISTS amostra_disco (
                id          BIGINT AUTO_INCREMENT PRIMARY KEY,
                coletado_em DATETIME     NOT NULL,
                nome        VARCHAR(60)  NOT NULL,
                caminho     VARCHAR(255) NOT NULL,
                total       BIGINT       NOT NULL,
                usado       BIGINT       NOT NULL,
                pct         DOUBLE       NOT NULL,
                modelo      VARCHAR(120) NULL,
                tipo        VARCHAR(10)  NULL,
                temperatura DOUBLE       NULL,
                estado      VARCHAR(12)  NULL,
                KEY ix_amostra_disco_coletado (coletado_em, nome)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    private static final String COLUNAS_TEMPERATURA_DISCO = """
            ALTER TABLE amostra_disco
                ADD COLUMN IF NOT EXISTS modelo      VARCHAR(120) NULL,
                ADD COLUMN IF NOT EXISTS tipo        VARCHAR(10)  NULL,
                ADD COLUMN IF NOT EXISTS temperatura DOUBLE       NULL,
                ADD COLUMN IF NOT EXISTS estado      VARCHAR(12)  NULL
            """;

    private static final String COLUNAS_SISTEMA = """
            ALTER TABLE amostra_servidor
                ADD COLUMN IF NOT EXISTS psi_cpu            DOUBLE NULL,
                ADD COLUMN IF NOT EXISTS psi_mem            DOUBLE NULL,
                ADD COLUMN IF NOT EXISTS psi_io             DOUBLE NULL,
                ADD COLUMN IF NOT EXISTS gpu_pct            DOUBLE NULL,
                ADD COLUMN IF NOT EXISTS cpu_limite_pct     DOUBLE NULL,
                ADD COLUMN IF NOT EXISTS disco_latencia_ms  DOUBLE NULL,
                ADD COLUMN IF NOT EXISTS disco_ocupacao_pct DOUBLE NULL,
                ADD COLUMN IF NOT EXISTS rede_erros         BIGINT NULL
            """;

    private static final String SERIE_DISCOS = """
            SELECT nome, HOUR(coletado_em) * 60 + FLOOR(MINUTE(coletado_em) / 5) * 5 AS minuto,
                   AVG(temperatura) AS temperatura
              FROM amostra_disco
             WHERE coletado_em >= ? AND coletado_em < ? AND temperatura IS NOT NULL
             GROUP BY nome, minuto
             ORDER BY nome, minuto
            """;

    private static final String INSERIR = """
            INSERT INTO amostra_servidor (coletado_em, intervalo_seg, cpu_pct, iowait_pct, load1, load5, load15,
                processos, mem_total, mem_usada, mem_pct, swap_total, swap_usada, swap_pct,
                temp_max, temp_soc, temp_cpu, temp_gpu, rede_rx_bps, rede_tx_bps, disco_leitura_bps, disco_escrita_bps,
                psi_cpu, psi_mem, psi_io, gpu_pct, cpu_limite_pct, disco_latencia_ms, disco_ocupacao_pct, rede_erros)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String AGREGADOS = """
            COUNT(*) AS amostras,
            MIN(cpu_pct) AS cpu_min, AVG(cpu_pct) AS cpu_med, MAX(cpu_pct) AS cpu_max,
            MIN(mem_pct) AS mem_min, AVG(mem_pct) AS mem_med, MAX(mem_pct) AS mem_max,
            MIN(temp_max) AS temp_min, AVG(temp_max) AS temp_med, MAX(temp_max) AS temp_maxima,
            MIN(load1) AS load_min, AVG(load1) AS load_med, MAX(load1) AS load_max,
            MAX(swap_pct) AS swap_max, AVG(iowait_pct) AS iowait_med,
            SUM(rede_rx_bps * intervalo_seg) AS rede_rx, SUM(rede_tx_bps * intervalo_seg) AS rede_tx,
            SUM(disco_leitura_bps * intervalo_seg) AS disco_lido, SUM(disco_escrita_bps * intervalo_seg) AS disco_escrito,
            AVG(psi_cpu) AS psi_cpu_med, MAX(psi_cpu) AS psi_cpu_max, AVG(psi_mem) AS psi_mem_med, MAX(psi_mem) AS psi_mem_max,
            AVG(psi_io) AS psi_io_med, MAX(psi_io) AS psi_io_max, AVG(gpu_pct) AS gpu_med, MAX(gpu_pct) AS gpu_max,
            MIN(cpu_limite_pct) AS cpu_limite_min, SUM(cpu_limite_pct < 99.5) AS minutos_limitada,
            AVG(disco_latencia_ms) AS lat_med, MAX(disco_latencia_ms) AS lat_max, MAX(disco_ocupacao_pct) AS ocup_max,
            SUM(rede_erros) AS rede_erros
            """;

    private static final String SERIE = """
            SELECT HOUR(coletado_em) * 60 + FLOOR(MINUTE(coletado_em) / 5) * 5 AS minuto,
                   AVG(cpu_pct) AS cpu, MAX(cpu_pct) AS cpu_max, AVG(mem_pct) AS mem, AVG(swap_pct) AS swap,
                   AVG(temp_max) AS temp, MAX(temp_max) AS temp_max, AVG(load1) AS carga, AVG(iowait_pct) AS iowait,
                   AVG(rede_rx_bps) AS rx, AVG(rede_tx_bps) AS tx,
                   AVG(disco_leitura_bps) AS leitura, AVG(disco_escrita_bps) AS escrita,
                   AVG(psi_cpu) AS psi_cpu, AVG(psi_mem) AS psi_mem, AVG(psi_io) AS psi_io, AVG(gpu_pct) AS gpu,
                   MIN(cpu_limite_pct) AS cpu_limite, AVG(disco_latencia_ms) AS lat, MAX(disco_latencia_ms) AS lat_max,
                   AVG(disco_ocupacao_pct) AS ocup, SUM(rede_erros) AS rede_erros
              FROM amostra_servidor
             WHERE coletado_em >= ? AND coletado_em < ?
             GROUP BY minuto
             ORDER BY minuto
            """;

    private static final String DISCOS_DO_DIA = """
            SELECT d.nome, d.caminho, d.total, d.usado, d.pct, d.modelo, d.tipo, d.temperatura, d.estado,
                   u.temp_med, u.temp_max
              FROM amostra_disco d
              JOIN (SELECT nome, MAX(coletado_em) AS ultima, AVG(temperatura) AS temp_med, MAX(temperatura) AS temp_max
                      FROM amostra_disco
                     WHERE coletado_em >= ? AND coletado_em < ?
                     GROUP BY nome) u ON u.nome = d.nome AND u.ultima = d.coletado_em
             ORDER BY d.id
            """;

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

    public void inserirDiscos(LocalDateTime coletadoEm, List<LeitorSistema.EspacoDisco> discos) {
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

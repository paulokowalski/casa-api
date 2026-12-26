package com.kowalski.casaapi.servidor;

final class ConsultasDoServidor {

    static final String TABELA_AMOSTRA = """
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

    static final String TABELA_DISCO = """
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

    static final String COLUNAS_TEMPERATURA_DISCO = """
            ALTER TABLE amostra_disco
                ADD COLUMN IF NOT EXISTS modelo      VARCHAR(120) NULL,
                ADD COLUMN IF NOT EXISTS tipo        VARCHAR(10)  NULL,
                ADD COLUMN IF NOT EXISTS temperatura DOUBLE       NULL,
                ADD COLUMN IF NOT EXISTS estado      VARCHAR(12)  NULL
            """;

    static final String COLUNAS_SISTEMA = """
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

    static final String SERIE_DISCOS = """
            SELECT nome, HOUR(coletado_em) * 60 + FLOOR(MINUTE(coletado_em) / 5) * 5 AS minuto,
                   AVG(temperatura) AS temperatura
              FROM amostra_disco
             WHERE coletado_em >= ? AND coletado_em < ? AND temperatura IS NOT NULL
             GROUP BY nome, minuto
             ORDER BY nome, minuto
            """;

    static final String INSERIR = """
            INSERT INTO amostra_servidor (coletado_em, intervalo_seg, cpu_pct, iowait_pct, load1, load5, load15,
                processos, mem_total, mem_usada, mem_pct, swap_total, swap_usada, swap_pct,
                temp_max, temp_soc, temp_cpu, temp_gpu, rede_rx_bps, rede_tx_bps, disco_leitura_bps, disco_escrita_bps,
                psi_cpu, psi_mem, psi_io, gpu_pct, cpu_limite_pct, disco_latencia_ms, disco_ocupacao_pct, rede_erros)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    static final String AGREGADOS = """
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

    static final String SERIE = """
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

    static final String DISCOS_DO_DIA = """
            SELECT d.nome, d.caminho, d.total, d.usado, d.pct, d.modelo, d.tipo, d.temperatura, d.estado,
                   u.temp_med, u.temp_max
              FROM amostra_disco d
              JOIN (SELECT nome, MAX(coletado_em) AS ultima, AVG(temperatura) AS temp_med, MAX(temperatura) AS temp_max
                      FROM amostra_disco
                     WHERE coletado_em >= ? AND coletado_em < ?
                     GROUP BY nome) u ON u.nome = d.nome AND u.ultima = d.coletado_em
             ORDER BY d.id
            """;

    static final String PICO_DOS_DISCOS =
            "MAX(temperatura) AS pico_todos, MAX(CASE WHEN tipo IN ('nvme', 'ssd') THEN NULL ELSE temperatura END) AS pico_hds";

    static final String USO_DOS_DISCOS_POR_DIA = """
            SELECT d.nome, DATE(d.coletado_em) AS dia, d.total, d.usado, d.pct
              FROM amostra_disco d
              JOIN (SELECT nome, MAX(coletado_em) AS ultima
                      FROM amostra_disco
                     WHERE coletado_em >= ?
                     GROUP BY nome, DATE(coletado_em)) u ON u.nome = d.nome AND u.ultima = d.coletado_em
             ORDER BY d.nome, d.coletado_em
            """;

    private ConsultasDoServidor() {
    }
}

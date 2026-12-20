package com.kowalski.casaapi.servidor;

final class ConsultasDoHost {

    static final String TABELA_HOST = """
            CREATE TABLE IF NOT EXISTS amostra_host (
                id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
                coletado_em         DATETIME NOT NULL,
                internet_ok         BOOLEAN  NULL,
                internet_ms         DOUBLE   NULL,
                gateway_ms          DOUBLE   NULL,
                dns_ok              BOOLEAN  NULL,
                dns_ms              DOUBLE   NULL,
                tailscale_online    BOOLEAN  NULL,
                npu_pct             DOUBLE   NULL,
                alertas             INT      NOT NULL,
                pendentes           INT      NOT NULL,
                servicos_falhos     INT      NOT NULL,
                discos_desmontados  INT      NOT NULL,
                kernel_eventos_24h  INT      NULL,
                apt_pendentes       INT      NULL,
                apt_seguranca       INT      NULL,
                reinicio_necessario BOOLEAN  NULL,
                backup_idade_seg    BIGINT   NULL,
                backup_ok           BOOLEAN  NULL,
                containers_reinicios BIGINT  NULL,
                KEY ix_amostra_host_coletado (coletado_em)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    static final String TABELA_EVENTO = """
            CREATE TABLE IF NOT EXISTS evento_host (
                id       BIGINT AUTO_INCREMENT PRIMARY KEY,
                quando   DATETIME     NOT NULL,
                tipo     VARCHAR(20)  NOT NULL,
                chave    VARCHAR(190) NOT NULL,
                nivel    VARCHAR(10)  NOT NULL,
                mensagem VARCHAR(500) NOT NULL,
                UNIQUE KEY ux_evento_host_chave (chave),
                KEY ix_evento_host_quando (quando)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    static final String AGREGADOS_HOST = """
            COUNT(*) AS amostras,
            COALESCE(SUM(internet_ok = FALSE), 0) AS sem_internet,
            MIN(internet_ms) AS net_min, AVG(internet_ms) AS net_med, MAX(internet_ms) AS net_max,
            AVG(gateway_ms) AS gw_med,
            COALESCE(SUM(dns_ok = FALSE), 0) AS dns_falha, AVG(dns_ms) AS dns_med,
            COALESCE(SUM(tailscale_online = FALSE), 0) AS ts_off,
            AVG(npu_pct) AS npu_med, MAX(npu_pct) AS npu_max,
            MAX(alertas) AS alertas_max, COALESCE(SUM(alertas > 0), 0) AS min_alerta,
            MAX(servicos_falhos) AS serv_max, COALESCE(SUM(discos_desmontados > 0), 0) AS min_desm,
            MAX(backup_idade_seg) AS bkp_max,
            MAX(containers_reinicios) - MIN(containers_reinicios) AS reinicios
            """;

    static final String SERIE_HOST = """
            SELECT HOUR(coletado_em) * 60 + FLOOR(MINUTE(coletado_em) / 5) * 5 AS minuto,
                   AVG(internet_ms) AS net, MAX(internet_ms) AS net_max, AVG(gateway_ms) AS gw, AVG(dns_ms) AS dns,
                   100 * AVG(internet_ok = FALSE) AS fora, AVG(npu_pct) AS npu
              FROM amostra_host
             WHERE coletado_em >= ? AND coletado_em < ?
             GROUP BY minuto
             ORDER BY minuto
            """;

    private ConsultasDoHost() {
    }
}

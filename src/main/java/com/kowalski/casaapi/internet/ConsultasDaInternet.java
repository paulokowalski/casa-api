package com.kowalski.casaapi.internet;

final class ConsultasDaInternet {

    static final String TABELA_AMOSTRA = """
            CREATE TABLE IF NOT EXISTS amostra_internet (
                id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
                coletado_em           DATETIME NOT NULL,
                online                BOOLEAN  NULL,
                roteador_ms           DOUBLE   NULL,
                roteador_perda        DOUBLE   NULL,
                modem_ms              DOUBLE   NULL,
                modem_perda           DOUBLE   NULL,
                cloudflare_ms         DOUBLE   NULL,
                cloudflare_max_ms     DOUBLE   NULL,
                cloudflare_jitter     DOUBLE   NULL,
                cloudflare_perda      DOUBLE   NULL,
                google_ms             DOUBLE   NULL,
                google_perda          DOUBLE   NULL,
                perda                 DOUBLE   NULL,
                dns_pihole_ok         BOOLEAN  NULL,
                dns_pihole_ms         DOUBLE   NULL,
                dns_cloudflare_ms     DOUBLE   NULL,
                dns_google_ms         DOUBLE   NULL,
                ip_publico            VARCHAR(45) NULL,
                pihole_bloqueadas_pct DOUBLE   NULL,
                pihole_consultas_24h  BIGINT   NULL,
                UNIQUE KEY ux_amostra_internet_coletado (coletado_em)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    static final String TABELA_VELOCIDADE = """
            CREATE TABLE IF NOT EXISTS teste_velocidade (
                id                BIGINT AUTO_INCREMENT PRIMARY KEY,
                testado_em        DATETIME NOT NULL,
                ok                BOOLEAN  NOT NULL,
                download_mbps     DOUBLE   NULL,
                upload_mbps       DOUBLE   NULL,
                latencia_ms       DOUBLE   NULL,
                jitter_ms         DOUBLE   NULL,
                latencia_carga_ms DOUBLE   NULL,
                bytes             BIGINT   NULL,
                erro              VARCHAR(250) NULL,
                UNIQUE KEY ux_teste_velocidade_testado (testado_em)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    static final String AGREGADOS = """
            COUNT(*) AS amostras, COALESCE(SUM(online = FALSE), 0) AS offline,
            MIN(cloudflare_ms) AS cf_min, AVG(cloudflare_ms) AS cf_med, MAX(cloudflare_max_ms) AS cf_max,
            AVG(cloudflare_jitter) AS jitter, AVG(perda) AS perda, COALESCE(SUM(perda > 0), 0) AS min_perda,
            AVG(roteador_ms) AS roteador, AVG(modem_ms) AS modem, AVG(google_ms) AS google,
            AVG(dns_pihole_ms) AS dns_pihole, COALESCE(SUM(dns_pihole_ok = FALSE), 0) AS dns_falha,
            AVG(dns_cloudflare_ms) AS dns_cf, COUNT(DISTINCT ip_publico) AS ips
            """;

    static final String AGREGADOS_VELOCIDADE = """
            COUNT(*) AS testes, MIN(download_mbps) AS d_min, AVG(download_mbps) AS d_med, MAX(download_mbps) AS d_max,
            MIN(upload_mbps) AS u_min, AVG(upload_mbps) AS u_med, MAX(upload_mbps) AS u_max
            """;

    static final String SERIE = """
            SELECT HOUR(coletado_em) * 60 + FLOOR(MINUTE(coletado_em) / 5) * 5 AS minuto,
                   AVG(roteador_ms) AS roteador, AVG(modem_ms) AS modem, AVG(cloudflare_ms) AS cf,
                   MAX(cloudflare_max_ms) AS cf_max, AVG(google_ms) AS google, AVG(cloudflare_jitter) AS jitter,
                   AVG(perda) AS perda, 100 * AVG(online = FALSE) AS offline,
                   AVG(dns_pihole_ms) AS dns_pihole, AVG(dns_cloudflare_ms) AS dns_cf, AVG(dns_google_ms) AS dns_google
              FROM amostra_internet
             WHERE coletado_em >= ? AND coletado_em < ?
             GROUP BY minuto
             ORDER BY minuto
            """;

    private ConsultasDaInternet() {
    }
}

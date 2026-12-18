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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

@Repository
public class HostRepository {

    private static final String TABELA_HOST = """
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

    private static final String TABELA_EVENTO = """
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

    private static final String AGREGADOS_HOST = """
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

    private static final String SERIE_HOST = """
            SELECT HOUR(coletado_em) * 60 + FLOOR(MINUTE(coletado_em) / 5) * 5 AS minuto,
                   AVG(internet_ms) AS net, MAX(internet_ms) AS net_max, AVG(gateway_ms) AS gw, AVG(dns_ms) AS dns,
                   100 * AVG(internet_ok = FALSE) AS fora, AVG(npu_pct) AS npu
              FROM amostra_host
             WHERE coletado_em >= ? AND coletado_em < ?
             GROUP BY minuto
             ORDER BY minuto
            """;

    private final JdbcTemplate jdbc;

    public HostRepository(@Qualifier(MonitorConfig.MONITOR) DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public void criarTabelas() {
        jdbc.execute(TABELA_HOST);
        jdbc.execute(TABELA_EVENTO);
    }

    public void inserirHost(AmostraHost a) {
        jdbc.update("""
                        INSERT INTO amostra_host (coletado_em, internet_ok, internet_ms, gateway_ms, dns_ok, dns_ms,
                            tailscale_online, npu_pct, alertas, pendentes, servicos_falhos, discos_desmontados,
                            kernel_eventos_24h, apt_pendentes, apt_seguranca, reinicio_necessario, backup_idade_seg,
                            backup_ok, containers_reinicios)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                a.coletadoEm(), a.internetOk(), a.internetMs(), a.gatewayMs(), a.dnsOk(), a.dnsMs(), a.tailscaleOnline(),
                a.npuPct(), a.alertas(), a.pendentes(), a.servicosFalhos(), a.discosDesmontados(), a.kernelEventos24h(),
                a.aptPendentes(), a.aptSeguranca(), a.reinicioNecessario(), a.backupIdadeSeg(), a.backupOk(),
                a.containersReinicios());
    }

    public int inserirEventos(List<EventosHost.Evento> eventos) {
        if (eventos.isEmpty()) return 0;
        int[] r = jdbc.batchUpdate("INSERT IGNORE INTO evento_host (quando, tipo, chave, nivel, mensagem) VALUES (?, ?, ?, ?, ?)",
                eventos.stream().map(e -> new Object[]{e.quando(), ColunasDoMonitor.corte(e.tipo(), 20), ColunasDoMonitor.corte(e.chave(), 190),
                        ColunasDoMonitor.corte(e.nivel(), 10), ColunasDoMonitor.corte(e.mensagem(), 500)}).toList());
        int n = 0;
        for (int x : r) if (x > 0) n++;
        return n;
    }

    public List<ServidorEventoResponse> eventos(LocalDateTime de, LocalDateTime ate, int limite) {
        return jdbc.query("SELECT quando, tipo, nivel, mensagem FROM evento_host WHERE quando >= ? AND quando < ?"
                        + " ORDER BY quando DESC, id DESC LIMIT ?",
                (rs, _) -> new ServidorEventoResponse(rs.getObject("quando", LocalDateTime.class), rs.getString("tipo"),
                        rs.getString("nivel"), rs.getString("mensagem")), de, ate, limite);
    }

    public List<ServidorHostDiaResponse.Ponto> serieHost(LocalDateTime de, LocalDateTime ate) {
        return jdbc.query(SERIE_HOST, (rs, _) -> {
            int minuto = rs.getInt("minuto");
            return new ServidorHostDiaResponse.Ponto("%02d:%02d".formatted(minuto / 60, minuto % 60),
                    ColunasDoMonitor.numero(rs, "net"), ColunasDoMonitor.numero(rs, "net_max"), ColunasDoMonitor.numero(rs, "gw"), ColunasDoMonitor.numero(rs, "dns"),
                    rs.getDouble("fora"), ColunasDoMonitor.numero(rs, "npu"));
        }, de, ate);
    }

    public ServidorHostDiaResponse.Resumo resumoHost(LocalDateTime de, LocalDateTime ate) {
        ServidorHostDiaResponse.Resumo r = jdbc.queryForObject(
                "SELECT " + AGREGADOS_HOST + " FROM amostra_host WHERE coletado_em >= ? AND coletado_em < ?",
                (rs, _) -> resumoHost(rs), de, ate);
        if (r == null || r.amostras() == 0) return null;
        return completarHost(r, de, ate);
    }

    public Map<LocalDate, ServidorHostDiaResponse.Resumo> resumoHostPorDia(LocalDateTime de, LocalDateTime ate) {
        Map<LocalDate, ServidorHostDiaResponse.Resumo> porDia = new LinkedHashMap<>();
        jdbc.query("SELECT DATE(coletado_em) AS dia, " + AGREGADOS_HOST
                        + " FROM amostra_host WHERE coletado_em >= ? AND coletado_em < ? GROUP BY DATE(coletado_em)",
                rs -> {
                    porDia.put(rs.getObject("dia", LocalDate.class), resumoHost(rs));
                }, de, ate);
        Map<LocalDate, long[]> eventos = new LinkedHashMap<>();
        jdbc.query("SELECT DATE(quando) AS dia, COUNT(*) AS n, SUM(nivel = 'erro') AS erros FROM evento_host"
                        + " WHERE quando >= ? AND quando < ? GROUP BY DATE(quando)",
                rs -> {
                    eventos.put(rs.getObject("dia", LocalDate.class), new long[]{rs.getLong("n"), rs.getLong("erros")});
                }, de, ate);
        porDia.replaceAll((dia, r) -> {
            long[] ev = eventos.getOrDefault(dia, new long[]{0, 0});
            return comEventos(r, ev[0], ev[1], null, null);
        });
        return porDia;
    }

    private ServidorHostDiaResponse.Resumo completarHost(ServidorHostDiaResponse.Resumo r, LocalDateTime de, LocalDateTime ate) {
        long[] ev = jdbc.queryForObject("SELECT COUNT(*) AS n, COALESCE(SUM(nivel = 'erro'), 0) AS erros FROM evento_host"
                + " WHERE quando >= ? AND quando < ?", (rs, _) -> new long[]{rs.getLong("n"), rs.getLong("erros")}, de, ate);
        record UltimaDoHost(Long aptPendentes, Boolean reinicioNecessario) {
        }
        UltimaDoHost u = jdbc.query("SELECT apt_pendentes, reinicio_necessario FROM amostra_host"
                        + " WHERE coletado_em >= ? AND coletado_em < ? ORDER BY coletado_em DESC LIMIT 1",
                (rs, _) -> new UltimaDoHost(ColunasDoMonitor.inteiro(rs, "apt_pendentes"), logicoOuNulo(rs, "reinicio_necessario")), de, ate)
                .stream().findFirst().orElse(new UltimaDoHost(null, null));
        return comEventos(r, ev == null ? 0 : ev[0], ev == null ? 0 : ev[1], u.aptPendentes(), u.reinicioNecessario());
    }

    private static ServidorHostDiaResponse.Resumo comEventos(ServidorHostDiaResponse.Resumo r, long eventos, long erros,
                                                             Long apt, Boolean reboot) {
        return new ServidorHostDiaResponse.Resumo(r.amostras(), r.minutosSemInternet(), r.internetLatencia(),
                r.gatewayLatenciaMedia(), r.minutosDnsFalhando(), r.dnsTempoMedio(), r.minutosTailscaleOffline(), r.npu(),
                r.alertasMax(), r.minutosComAlerta(), r.servicosFalhosMax(), r.minutosDiscoDesmontado(),
                r.backupIdadeMaxHoras(), r.containersReinicios(), apt, reboot, eventos, erros);
    }

    private static ServidorHostDiaResponse.Resumo resumoHost(ResultSet rs) throws SQLException {
        Long bkp = ColunasDoMonitor.inteiro(rs, "bkp_max");
        return new ServidorHostDiaResponse.Resumo(rs.getLong("amostras"), rs.getLong("sem_internet"),
                new Faixa(ColunasDoMonitor.numero(rs, "net_min"), ColunasDoMonitor.numero(rs, "net_med"), ColunasDoMonitor.numero(rs, "net_max")), ColunasDoMonitor.numero(rs, "gw_med"),
                rs.getLong("dns_falha"), ColunasDoMonitor.numero(rs, "dns_med"), rs.getLong("ts_off"),
                new Faixa(null, ColunasDoMonitor.numero(rs, "npu_med"), ColunasDoMonitor.numero(rs, "npu_max")),
                rs.getLong("alertas_max"), rs.getLong("min_alerta"), rs.getLong("serv_max"), rs.getLong("min_desm"),
                bkp == null ? null : Math.round(bkp / 360.0) / 10.0, ColunasDoMonitor.inteiro(rs, "reinicios"), null, null, 0, 0);
    }

    private static Boolean logicoOuNulo(ResultSet rs, String coluna) throws SQLException {
        boolean v = rs.getBoolean(coluna);
        return rs.wasNull() ? null : v;
    }

    public int apagarHostAntesDe(LocalDateTime limite) {
        return jdbc.update("DELETE FROM amostra_host WHERE coletado_em < ?", limite)
                + jdbc.update("DELETE FROM evento_host WHERE quando < ?", limite);
    }
}

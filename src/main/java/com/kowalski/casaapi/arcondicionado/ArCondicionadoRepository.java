package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ResumoDia;
import com.kowalski.casaapi.config.monitor.MonitorConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ArCondicionadoRepository {

    private static final String TABELA = """
            CREATE TABLE IF NOT EXISTS amostra_ar_condicionado (
                id           BIGINT AUTO_INCREMENT PRIMARY KEY,
                coletado_em  DATETIME     NOT NULL,
                recebido_em  DATETIME     NOT NULL,
                aparelho     VARCHAR(100) NOT NULL,
                nome         VARCHAR(100) NULL,
                modo         VARCHAR(16)  NOT NULL,
                ligado       BOOLEAN      NOT NULL,
                esforco      VARCHAR(12)  NOT NULL,
                ajustado     DOUBLE       NULL,
                ambiente     DOUBLE       NULL,
                filtro       DOUBLE       NULL,
                potencia     DOUBLE       NULL,
                UNIQUE KEY ux_amostra_ar_condicionado_aparelho (aparelho, coletado_em),
                KEY ix_amostra_ar_condicionado_coletado (coletado_em)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;

    private static final String POR_DIA = """
            SELECT DATE(coletado_em) AS dia, aparelho, COALESCE(MAX(nome), aparelho) AS nome, COUNT(*) AS minutos,
                   COALESCE(SUM(ligado), 0) AS ligado, COALESCE(SUM(esforco = 'MAXIMO'), 0) AS no_maximo,
                   MIN(CASE WHEN ligado THEN ajustado END) AS menor_ajustado, MAX(ambiente) AS maior_ambiente,
                   ROUND(SUM(potencia) / 60000, 2) AS kwh,
                   COALESCE(SUM(potencia IS NULL AND modo <> 'off'), 0) AS sem_potencia
              FROM amostra_ar_condicionado
             WHERE coletado_em >= ? AND coletado_em < ?
             GROUP BY DATE(coletado_em), aparelho
             ORDER BY dia DESC, nome
            """;

    private static final String POR_HORA = """
            SELECT aparelho, MAX(nome) AS nome, HOUR(coletado_em) AS hora, COUNT(*) AS minutos,
                   COALESCE(SUM(ligado), 0) AS ligado
              FROM amostra_ar_condicionado
             WHERE coletado_em >= ? AND coletado_em < ?
             GROUP BY aparelho, HOUR(coletado_em)
             ORDER BY aparelho, hora
            """;

    private static final String KWH_POR_HORA = """
            SELECT aparelho, TIMESTAMP(DATE(coletado_em), MAKETIME(HOUR(coletado_em), 0, 0)) AS hora,
                   SUM(potencia) / 60000 AS kwh
              FROM amostra_ar_condicionado
             WHERE coletado_em >= ? AND coletado_em < ? AND potencia IS NOT NULL
             GROUP BY aparelho, DATE(coletado_em), HOUR(coletado_em)
            """;

    private final JdbcTemplate jdbc;

    public ArCondicionadoRepository(@Qualifier(MonitorConfig.MONITOR) DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public void criarTabela() {
        jdbc.execute(TABELA);
        jdbc.execute("ALTER TABLE amostra_ar_condicionado ADD COLUMN IF NOT EXISTS potencia DOUBLE NULL");
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS ar_condicionado_aparelho (
                    aparelho         VARCHAR(100) NOT NULL PRIMARY KEY,
                    potencia_nominal DOUBLE       NULL
                )""");
    }

    public List<ReferenciaHistorica> referencias(LocalDateTime desde) {
        return jdbc.query("""
                        SELECT DISTINCT aparelho,
                               PERCENTILE_DISC(0.95) WITHIN GROUP (ORDER BY potencia) OVER (PARTITION BY aparelho) AS p95,
                               COUNT(*) OVER (PARTITION BY aparelho) AS minutos
                          FROM amostra_ar_condicionado
                         WHERE coletado_em >= ? AND ligado AND potencia IS NOT NULL
                        """,
                (rs, _) -> new ReferenciaHistorica(rs.getString("aparelho"), rs.getDouble("p95"), rs.getLong("minutos")),
                desde);
    }

    public Map<String, Double> potenciasNominais() {
        Map<String, Double> r = new HashMap<>();
        jdbc.query("SELECT aparelho, potencia_nominal FROM ar_condicionado_aparelho WHERE potencia_nominal IS NOT NULL",
                (RowCallbackHandler) rs -> r.put(rs.getString(1), rs.getDouble(2)));
        return r;
    }

    public void definirPotenciaNominal(String aparelho, Double watts) {
        jdbc.update("""
                INSERT INTO ar_condicionado_aparelho (aparelho, potencia_nominal) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE potencia_nominal = VALUES(potencia_nominal)
                """, aparelho, watts);
    }

    public void gravar(LocalDateTime minuto, LocalDateTime recebidoEm, Leitura l, Esforco esforco) {
        jdbc.update("""
                        INSERT INTO amostra_ar_condicionado (coletado_em, recebido_em, aparelho, nome, modo, ligado, esforco,
                            ajustado, ambiente, filtro, potencia)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE recebido_em = VALUES(recebido_em), nome = VALUES(nome),
                            modo = VALUES(modo), ligado = VALUES(ligado), esforco = VALUES(esforco),
                            ajustado = VALUES(ajustado), ambiente = VALUES(ambiente), filtro = VALUES(filtro),
                            potencia = VALUES(potencia)
                        """,
                minuto, recebidoEm, l.aparelho(), l.nome(), l.modo(), Esforco.ligado(l.modo()),
                esforco.name(), l.ajustado(), l.ambiente(), l.filtro(), l.potencia());
    }

    public List<Minuto> minutos(LocalDateTime de, LocalDateTime ate) {
        return jdbc.query("""
                        SELECT * FROM amostra_ar_condicionado
                         WHERE coletado_em >= ? AND coletado_em < ?
                         ORDER BY coletado_em, aparelho
                        """,
                (rs, _) -> new Minuto(rs.getObject("coletado_em", LocalDateTime.class),
                        rs.getObject("recebido_em", LocalDateTime.class),
                        new Leitura(rs.getString("aparelho"), rs.getString("nome"), rs.getString("modo"),
                                numero(rs, "ajustado"), numero(rs, "ambiente"), numero(rs, "filtro"), numero(rs, "potencia")),
                        Esforco.valueOf(rs.getString("esforco"))),
                de, ate);
    }

    public List<ResumoDia> porDia(LocalDateTime de, LocalDateTime ate) {
        return jdbc.query(POR_DIA, (rs, _) -> new ResumoDia(rs.getObject("dia", LocalDate.class),
                rs.getString("aparelho"), rs.getString("nome"), rs.getLong("ligado"), rs.getLong("no_maximo"),
                rs.getLong("minutos"), numero(rs, "menor_ajustado"), numero(rs, "maior_ambiente"), kwh(rs),
                rs.getLong("sem_potencia")), de, ate);
    }

    public List<ContagemHora> porHora(LocalDateTime de, LocalDateTime ate) {
        return jdbc.query(POR_HORA, (rs, _) -> new ContagemHora(rs.getString("aparelho"), rs.getString("nome"),
                rs.getInt("hora"), rs.getLong("minutos"), rs.getLong("ligado")), de, ate);
    }

    public List<ConsumoDaHora> kwhPorHora(LocalDateTime de, LocalDateTime ate) {
        return jdbc.query(KWH_POR_HORA, (rs, _) -> new ConsumoDaHora(rs.getString("aparelho"),
                rs.getObject("hora", LocalDateTime.class), rs.getDouble("kwh")), de, ate);
    }

    public int apagarAntesDe(LocalDateTime limite) {
        return jdbc.update("DELETE FROM amostra_ar_condicionado WHERE coletado_em < ?", limite);
    }

    public record ConsumoDaHora(String aparelho, LocalDateTime hora, double kwh) {
    }

    public record ReferenciaHistorica(String aparelho, double potencia, long minutos) {
    }

    public record ContagemHora(String aparelho, String nome, int hora, long minutos, long ligado) {
    }

    private static Double kwh(ResultSet rs) throws SQLException {
        double v = rs.getDouble("kwh");
        return rs.wasNull() ? null : v;
    }

    private static Double numero(ResultSet rs, String coluna) throws SQLException {
        double v = rs.getDouble(coluna);
        return rs.wasNull() ? null : Math.round(v * 10) / 10.0;
    }
}

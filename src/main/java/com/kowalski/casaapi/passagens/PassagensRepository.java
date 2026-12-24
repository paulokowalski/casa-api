package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.PassagensResponse.Ponto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class PassagensRepository {

    private static final String TRECHO = "p.rota, p.origem, p.destino, p.ida, p.volta";
    private static final String PRECOS_VALIDOS = "passagens.preco p JOIN passagens.rota r ON r.nome = p.rota "
            + "AND p.consultado_em >= COALESCE(r.precos_desde, '-infinity')";
    private static final String MESMO_TRECHO = "a.rota = s.rota AND a.origem = s.origem AND a.destino = s.destino "
            + "AND a.ida = s.ida AND a.volta IS NOT DISTINCT FROM s.volta AND a.consultado_em >= s.desde";

    private final NamedParameterJdbcTemplate jdbc;

    public record Robo(OffsetDateTime sincronizadoEm, double intervaloHoras, String moeda) {

        static final int BUSCAS_POR_RODADA = 30;
        static final int MINIMO_DA_MEDIA = 10;
        private static final int INTERVALO_PADRAO_HORAS = 6;

        Duration intervalo() {
            return Duration.ofMinutes(Math.round((intervaloHoras > 0 ? intervaloHoras : INTERVALO_PADRAO_HORAS) * 60));
        }
    }

    public record PrecosDoTrecho(Trecho trecho, String url, Ponto ultimo, Ponto minimo, int maximo, long buscas) {
    }

    public record SomaDoTrecho(Trecho trecho, LocalDate dia, int menor, long total, long buscas) {
    }

    public record AlertaEnviado(Trecho trecho, int preco, OffsetDateTime em) {
    }

    public Optional<Robo> robo() {
        return jdbc.query(
                "SELECT sincronizado_em, intervalo_horas, moeda FROM passagens.robo WHERE id = 1", Map.of(),
                (rs, _) -> new Robo(rs.getObject(1, OffsetDateTime.class), rs.getDouble(2), rs.getString(3)))
                .stream().findFirst();
    }

    public List<RotaMonitorada> rotas() {
        return jdbc.query("""
                SELECT (config || jsonb_build_object('id', id))::text AS config, precos_desde, atualizado_em
                FROM passagens.rota ORDER BY ordem, id""", Map.of(), (rs, _) -> {
            String config = rs.getString("config");
            return new RotaMonitorada(JsonMapper.shared().readValue(config, RotaConfigurada.class), json(config),
                    rs.getObject("precos_desde", OffsetDateTime.class), rs.getObject("atualizado_em", OffsetDateTime.class));
        });
    }

    public List<PrecosDoTrecho> precos(LocalDate hoje) {
        return jdbc.query("""
                WITH s AS (
                    SELECT %1$s, COALESCE(MIN(r.precos_desde), '-infinity') AS desde, COUNT(*) AS buscas,
                           MIN(p.preco) AS minimo, MAX(p.preco) AS maximo
                    FROM %2$s WHERE p.ida > :hoje GROUP BY %1$s)
                SELECT s.*, u.consultado_em AS u_em, u.preco AS u_preco, u.cias AS u_cias, u.escalas AS u_escalas, u.url,
                       m.consultado_em AS m_em, m.cias AS m_cias, m.escalas AS m_escalas
                FROM s
                CROSS JOIN LATERAL (SELECT * FROM passagens.preco a WHERE %3$s
                                    ORDER BY consultado_em DESC LIMIT 1) u
                CROSS JOIN LATERAL (SELECT * FROM passagens.preco a WHERE %3$s
                                    ORDER BY preco, consultado_em LIMIT 1) m
                ORDER BY s.rota, s.origem, s.destino, s.ida, s.volta
                """.formatted(TRECHO, PRECOS_VALIDOS, MESMO_TRECHO), Map.of("hoje", hoje), (rs, _) -> new PrecosDoTrecho(
                trecho(rs), rs.getString("url"),
                new Ponto(rs.getObject("u_em", OffsetDateTime.class), rs.getInt("u_preco"), rs.getString("u_cias"),
                        inteiro(rs, "u_escalas")),
                new Ponto(rs.getObject("m_em", OffsetDateTime.class), rs.getInt("minimo"), rs.getString("m_cias"),
                        inteiro(rs, "m_escalas")),
                rs.getInt("maximo"), rs.getLong("buscas")));
    }

    public List<SomaDoTrecho> somas(Instant desde) {
        return jdbc.query("""
                SELECT %1$s, (p.consultado_em AT TIME ZONE 'America/Sao_Paulo')::date AS dia, MIN(p.preco) AS menor,
                       SUM(p.preco) AS total, COUNT(*) AS buscas
                FROM %2$s WHERE p.consultado_em >= :desde GROUP BY %1$s, dia""".formatted(TRECHO, PRECOS_VALIDOS),
                Map.of("desde", desde.atOffset(ZoneOffset.UTC)),
                (rs, _) -> new SomaDoTrecho(trecho(rs), rs.getObject("dia", LocalDate.class), rs.getInt("menor"),
                        rs.getLong("total"), rs.getLong("buscas")));
    }

    public Optional<OffsetDateTime> ultimoPreco() {
        return Optional.ofNullable(jdbc.queryForObject("SELECT MAX(consultado_em) FROM passagens.preco", Map.of(),
                OffsetDateTime.class));
    }

    public List<AlertaEnviado> alertas() {
        return jdbc.query("""
                SELECT rota, origem, destino, ida, volta, preco, criado_em FROM passagens.alerta
                ORDER BY criado_em DESC LIMIT 100""", Map.of(), (rs, _) -> new AlertaEnviado(
                trecho(rs), rs.getInt("preco"), rs.getObject("criado_em", OffsetDateTime.class)));
    }

    public Map<Trecho, List<Ponto>> pontos(int dias, boolean porBusca, LocalDate hoje) {
        String filtro = "p.ida > :hoje" + (dias > 0 ? " AND p.consultado_em >= now() - make_interval(days => :dias)" : "");
        String sql = (porBusca
                ? "SELECT %1$s, p.consultado_em AS em, p.preco, p.cias, p.escalas FROM %3$s WHERE %2$s ORDER BY p.consultado_em"
                : """
                SELECT %1$s,
                       date_trunc('day', p.consultado_em AT TIME ZONE 'America/Sao_Paulo') AT TIME ZONE 'America/Sao_Paulo' AS em,
                       MIN(p.preco) AS preco, (array_agg(p.cias ORDER BY p.preco))[1] AS cias,
                       (array_agg(p.escalas ORDER BY p.preco))[1] AS escalas
                FROM %3$s WHERE %2$s
                GROUP BY %1$s, 6 ORDER BY 6""").formatted(TRECHO, filtro, PRECOS_VALIDOS);
        Map<Trecho, List<Ponto>> porTrecho = new HashMap<>();
        jdbc.query(sql, new MapSqlParameterSource("dias", dias).addValue("hoje", hoje), rs -> {
            porTrecho.computeIfAbsent(trecho(rs), _ -> new ArrayList<>()).add(new Ponto(
                    rs.getObject("em", OffsetDateTime.class), rs.getInt("preco"), rs.getString("cias"),
                    inteiro(rs, "escalas")));
        });
        return porTrecho;
    }

    private static Trecho trecho(ResultSet rs) throws SQLException {
        return new Trecho(rs.getString("rota"), rs.getString("origem"), rs.getString("destino"),
                rs.getObject("ida", LocalDate.class), rs.getObject("volta", LocalDate.class));
    }

    private static Integer inteiro(ResultSet rs, String coluna) throws SQLException {
        int v = rs.getInt(coluna);
        return rs.wasNull() ? null : v;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> json(String texto) {
        return JsonMapper.shared().readValue(texto, Map.class);
    }
}

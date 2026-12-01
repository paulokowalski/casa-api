package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.AlertaResponse;
import com.kowalski.casaapi.precos.PrecosDtos.Oferta;
import com.kowalski.casaapi.precos.PrecosDtos.Ponto;
import com.kowalski.casaapi.precos.PrecosDtos.Resumo;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class HistoricoDePrecosRepository {

    private static final String OFERTA = "consultado_em, preco, loja, fonte, titulo, url";
    private static final String OFERTA_P = "p.consultado_em, p.preco, p.loja, p.fonte, p.titulo, p.url";

    private final NamedParameterJdbcTemplate jdbc;

    public record Robo(OffsetDateTime sincronizadoEm, double intervaloHoras) {
    }

    public Optional<Robo> robo() {
        return jdbc.query("SELECT sincronizado_em, intervalo_horas FROM precos.robo WHERE id = 1", Map.of(),
                (rs, _) -> new Robo(rs.getObject(1, OffsetDateTime.class), rs.getDouble(2))).stream().findFirst();
    }

    public Map<Long, Resumo> resumos() {
        Map<Long, Oferta> ultimos = ofertas("ORDER BY produto_id, consultado_em DESC, preco");
        Map<Long, Oferta> minimos = ofertas("ORDER BY produto_id, preco, consultado_em");
        Map<Long, List<Oferta>> fontes = fontesDaUltimaRodada();
        Map<Long, Resumo> resumos = new HashMap<>();
        jdbc.query("""
                WITH rodada AS (
                    SELECT produto_id, consultado_em, MIN(preco) AS preco
                    FROM precos.preco GROUP BY produto_id, consultado_em)
                SELECT produto_id, COUNT(*) AS buscas, MAX(preco) AS maximo,
                       ROUND(AVG(preco) FILTER (WHERE consultado_em >= now() - interval '30 days'), 2) AS media
                FROM rodada GROUP BY produto_id""", rs -> {
            long id = rs.getLong("produto_id");
            resumos.put(id, new Resumo(ultimos.get(id), minimos.get(id), rs.getBigDecimal("maximo"),
                    rs.getBigDecimal("media"), rs.getLong("buscas"), fontes.getOrDefault(id, List.of())));
        });
        return resumos;
    }

    private Map<Long, List<Oferta>> fontesDaUltimaRodada() {
        Map<Long, List<Oferta>> r = new HashMap<>();
        jdbc.query("""
                SELECT produto_id, %s FROM (
                    SELECT DISTINCT ON (p.produto_id, p.fonte) p.produto_id, %s
                    FROM precos.preco p
                    JOIN (SELECT produto_id, MAX(consultado_em) AS em FROM precos.preco GROUP BY produto_id) u
                      ON u.produto_id = p.produto_id AND u.em = p.consultado_em
                    ORDER BY p.produto_id, p.fonte, p.preco) melhor_por_fonte
                ORDER BY produto_id, preco, fonte""".formatted(OFERTA, OFERTA_P), rs -> {
            r.computeIfAbsent(rs.getLong("produto_id"), _ -> new ArrayList<>()).add(oferta(rs));
        });
        return r;
    }

    private Map<Long, Oferta> ofertas(String ordem) {
        Map<Long, Oferta> r = new HashMap<>();
        jdbc.query("SELECT DISTINCT ON (produto_id) produto_id, %s FROM precos.preco %s".formatted(OFERTA, ordem),
                rs -> {
                    r.put(rs.getLong("produto_id"), oferta(rs));
                });
        return r;
    }

    public Map<Long, List<Ponto>> pontos(int dias, boolean porBusca) {
        String periodo = dias > 0 ? "WHERE consultado_em >= now() - make_interval(days => :dias)" : "";
        String sql = porBusca
                ? """
                SELECT DISTINCT ON (produto_id, consultado_em) produto_id, consultado_em AS em, preco, loja
                FROM precos.preco %s ORDER BY produto_id, consultado_em, preco""".formatted(periodo)
                : """
                SELECT produto_id,
                       date_trunc('day', consultado_em AT TIME ZONE 'America/Sao_Paulo') AT TIME ZONE 'America/Sao_Paulo' AS em,
                       MIN(preco) AS preco, (array_agg(loja ORDER BY preco))[1] AS loja
                FROM precos.preco %s
                GROUP BY produto_id, 2 ORDER BY 2""".formatted(periodo);
        Map<Long, List<Ponto>> r = new HashMap<>();
        jdbc.query(sql, new MapSqlParameterSource("dias", dias), rs -> {
            r.computeIfAbsent(rs.getLong("produto_id"), _ -> new ArrayList<>()).add(new Ponto(
                    rs.getObject("em", OffsetDateTime.class), rs.getBigDecimal("preco"), rs.getString("loja")));
        });
        return r;
    }

    public List<AlertaResponse> alertas() {
        return jdbc.query("""
                SELECT a.produto_id, p.nome, a.preco, a.loja, a.url, a.motivos, a.criado_em
                FROM precos.alerta a JOIN precos.produto p ON p.id = a.produto_id
                ORDER BY a.criado_em DESC LIMIT 100""", Map.of(), (rs, _) -> new AlertaResponse(
                rs.getLong("produto_id"), rs.getString("nome"), rs.getBigDecimal("preco"), rs.getString("loja"),
                rs.getString("url"), rs.getString("motivos"), rs.getObject("criado_em", OffsetDateTime.class)));
    }

    private static Oferta oferta(ResultSet rs) throws SQLException {
        return new Oferta(rs.getObject("consultado_em", OffsetDateTime.class), rs.getBigDecimal("preco"),
                rs.getString("loja"), rs.getString("fonte"), rs.getString("titulo"), rs.getString("url"));
    }
}

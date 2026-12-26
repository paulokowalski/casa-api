package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.AlertaResponse;
import com.kowalski.casaapi.precos.PrecosDtos.FaixaDePrecos;
import com.kowalski.casaapi.precos.PrecosDtos.Oferta;
import com.kowalski.casaapi.precos.PrecosDtos.Ponto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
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

    public record Numeros(Oferta ultimo, Oferta minimo, BigDecimal maximo, BigDecimal media30Dias, long buscasDaMedia,
                          long buscas, List<Oferta> fontes) {
    }

    public record AnuncioGuardado(String titulo, long precos) {

        String tituloLimpo() {
            return TituloDoAnuncio.ler(titulo, null).texto();
        }

        boolean contem(String palavra) {
            return FiltroDeTitulo.normalizarTitulo(tituloLimpo()).contains(palavra);
        }
    }

    public Optional<Robo> robo() {
        return jdbc.query("SELECT sincronizado_em, intervalo_horas FROM precos.robo WHERE id = 1", Map.of(),
                (rs, _) -> new Robo(rs.getObject(1, OffsetDateTime.class), rs.getDouble(2))).stream().findFirst();
    }

    public Map<Long, Numeros> numeros() {
        Map<Long, Oferta> ultimos = ofertas("ORDER BY produto_id, consultado_em DESC, preco");
        Map<Long, Oferta> minimos = ofertas("ORDER BY produto_id, preco, consultado_em");
        Map<Long, List<Oferta>> fontes = fontesDaUltimaRodada();
        Map<Long, Numeros> numeros = new HashMap<>();
        jdbc.query("""
                WITH rodada AS (
                    SELECT produto_id, consultado_em, MIN(preco) AS preco
                    FROM precos.preco GROUP BY produto_id, consultado_em)
                SELECT produto_id, COUNT(*) AS buscas, MAX(preco) AS maximo,
                       ROUND(AVG(preco) FILTER (WHERE consultado_em >= now() - interval '30 days'), 2) AS media,
                       COUNT(*) FILTER (WHERE consultado_em >= now() - interval '30 days') AS buscas_da_media
                FROM rodada GROUP BY produto_id""", rs -> {
            long id = rs.getLong("produto_id");
            numeros.put(id, new Numeros(ultimos.get(id), minimos.get(id), rs.getBigDecimal("maximo"),
                    rs.getBigDecimal("media"), rs.getLong("buscas_da_media"), rs.getLong("buscas"),
                    fontes.getOrDefault(id, List.of())));
        });
        return numeros;
    }

    public Map<Long, FaixaDePrecos> faixas(ZonedDateTime desde) {
        Map<Long, FaixaDePrecos> faixas = new HashMap<>();
        jdbc.query("""
                WITH dia AS (
                    SELECT produto_id, MIN(preco) AS preco FROM precos.preco WHERE consultado_em >= :desde
                    GROUP BY produto_id, (consultado_em AT TIME ZONE 'America/Sao_Paulo')::date)
                SELECT produto_id, MIN(preco) AS menor, MAX(preco) AS maior, ROUND(AVG(preco), 2) AS media, COUNT(*) AS dias
                FROM dia GROUP BY produto_id""", Map.of("desde", desde.toOffsetDateTime()), rs -> {
            faixas.put(rs.getLong("produto_id"), new FaixaDePrecos(rs.getBigDecimal("menor"), rs.getBigDecimal("maior"),
                    rs.getBigDecimal("media"), rs.getInt("dias")));
        });
        return faixas;
    }

    public Optional<BigDecimal> media(long produtoId, ZonedDateTime desde, ZonedDateTime antesDe, int minimoDeBuscas) {
        return jdbc.queryForList("""
                SELECT ROUND(AVG(preco), 2) FROM (
                    SELECT MIN(preco) AS preco FROM precos.preco
                    WHERE produto_id = :produto AND consultado_em >= :desde AND consultado_em < :antesDe
                    GROUP BY consultado_em) rodada
                HAVING COUNT(*) >= :minimo""", Map.of("produto", produtoId, "desde", desde.toOffsetDateTime(),
                "antesDe", antesDe.toOffsetDateTime(), "minimo", minimoDeBuscas), BigDecimal.class).stream().findFirst();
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

    public Map<Long, Integer> falhasSeguidas() {
        Map<Long, Integer> falhas = new HashMap<>();
        jdbc.query("SELECT produto_id, falhas_seguidas FROM precos.estado WHERE falhas_seguidas > 0",
                rs -> {
                    falhas.put(rs.getLong("produto_id"), rs.getInt("falhas_seguidas"));
                });
        return falhas;
    }

    public List<AnuncioGuardado> anuncios(long produtoId) {
        return jdbc.query("""
                SELECT titulo, COUNT(*) AS precos FROM precos.preco
                WHERE produto_id = :produto AND titulo IS NOT NULL GROUP BY titulo ORDER BY titulo""",
                Map.of("produto", produtoId), (rs, _) -> new AnuncioGuardado(rs.getString("titulo"), rs.getLong("precos")));
    }

    public long apagarAnuncios(long produtoId, List<String> titulos) {
        var filtro = Map.of("produto", produtoId, "titulos", titulos);
        jdbc.update("""
                DELETE FROM precos.alerta a USING precos.preco p
                WHERE a.produto_id = :produto AND p.produto_id = a.produto_id AND p.consultado_em = a.criado_em
                  AND p.url IS NOT DISTINCT FROM a.url AND p.titulo IN (:titulos)""", filtro);
        return jdbc.update("DELETE FROM precos.preco WHERE produto_id = :produto AND titulo IN (:titulos)", filtro);
    }

    public void esquecerEstado(long produtoId) {
        jdbc.update("DELETE FROM precos.estado WHERE produto_id = :produto", Map.of("produto", produtoId));
    }

    private static Oferta oferta(ResultSet rs) throws SQLException {
        BigDecimal preco = rs.getBigDecimal("preco");
        var titulo = TituloDoAnuncio.ler(rs.getString("titulo"), preco);
        return new Oferta(rs.getObject("consultado_em", OffsetDateTime.class), preco, rs.getString("loja"),
                rs.getString("fonte"), titulo.texto(), rs.getString("url"), titulo.cashback());
    }
}

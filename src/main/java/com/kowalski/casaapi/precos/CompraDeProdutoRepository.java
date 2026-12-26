package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.Vigia;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CompraDeProdutoRepository {

    private static final String COMPRAS = """
            SELECT id, produto_id, produto, loja, valor_pago, media_da_epoca, comprado_em, vigiar_ate
            FROM precos.compra""";

    private final NamedParameterJdbcTemplate jdbc;

    public record NovaCompra(long produtoId, String produto, CompraDeProdutoInput dados, BigDecimal media, Long pessoaId,
                             LocalDate vigiarAte) {
    }

    public List<CompraDeProduto> todas() {
        return jdbc.query(COMPRAS + " ORDER BY comprado_em DESC, id DESC", (rs, _) -> compra(rs));
    }

    public Optional<CompraDeProduto> buscar(long id) {
        return jdbc.query(COMPRAS + " WHERE id = :id", Map.of("id", id), (rs, _) -> compra(rs)).stream().findFirst();
    }

    public Long inserir(NovaCompra nova) {
        return jdbc.queryForObject("""
                INSERT INTO precos.compra (produto_id, produto, loja, valor_pago, media_da_epoca, comprado_por, comprado_em,
                                           vigiar_ate)
                VALUES (:produtoId, :produto, :loja, :valor, :media, :pessoa, :compradoEm, :vigiarAte)
                RETURNING id""", parametros(nova.dados(), nova.media(), nova.vigiarAte())
                .addValue("produtoId", nova.produtoId()).addValue("produto", nova.produto())
                .addValue("pessoa", nova.pessoaId()), Long.class);
    }

    public void atualizar(long id, CompraDeProdutoInput dados, BigDecimal media, LocalDate vigiarAte) {
        jdbc.update("""
                UPDATE precos.compra
                SET loja = :loja, valor_pago = :valor, media_da_epoca = :media, comprado_em = :compradoEm,
                    vigiar_ate = :vigiarAte
                WHERE id = :id""", parametros(dados, media, vigiarAte).addValue("id", id));
    }

    public boolean remover(long id) {
        return jdbc.update("DELETE FROM precos.compra WHERE id = :id", Map.of("id", id)) > 0;
    }

    public Map<Long, Vigia> vigias(LocalDate hoje) {
        Map<Long, Vigia> vigias = new HashMap<>();
        jdbc.query("SELECT produto_id, valor_pago, vigiar_ate FROM precos.compra WHERE vigiar_ate >= :hoje",
                Map.of("hoje", hoje), rs -> {
                    vigias.put(rs.getLong("produto_id"),
                            new Vigia(rs.getBigDecimal("valor_pago"), rs.getObject("vigiar_ate", LocalDate.class)));
                });
        return vigias;
    }

    public void encerrarVigia(long produtoId) {
        jdbc.update("UPDATE precos.compra SET vigiar_ate = NULL WHERE produto_id = :produto AND vigiar_ate IS NOT NULL",
                Map.of("produto", produtoId));
    }

    public int pausarVigiasVencidas(LocalDate hoje, Instant agora) {
        return jdbc.update("""
                WITH vencida AS (
                    UPDATE precos.compra SET vigiar_ate = NULL WHERE vigiar_ate < :hoje RETURNING produto_id)
                UPDATE precos.produto SET ativo = false, atualizado_em = :agora
                WHERE ativo AND id IN (SELECT produto_id FROM vencida)""",
                Map.of("hoje", hoje, "agora", agora.atOffset(ZoneOffset.UTC)));
    }

    private static MapSqlParameterSource parametros(CompraDeProdutoInput dados, BigDecimal media, LocalDate vigiarAte) {
        return new MapSqlParameterSource("loja", dados.loja()).addValue("valor", dados.valorPago())
                .addValue("media", media).addValue("compradoEm", dados.compradoEm()).addValue("vigiarAte", vigiarAte);
    }

    private static CompraDeProduto compra(ResultSet rs) throws SQLException {
        return new CompraDeProduto(rs.getLong("id"), rs.getObject("produto_id", Long.class), rs.getString("produto"),
                rs.getString("loja"), rs.getBigDecimal("valor_pago"), rs.getBigDecimal("media_da_epoca"),
                rs.getObject("comprado_em", LocalDate.class), rs.getObject("vigiar_ate", LocalDate.class));
    }
}

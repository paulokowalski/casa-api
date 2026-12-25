package com.kowalski.casaapi.passagens;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class CompraDePassagemRepository {

    private static final String COMPRAS = """
            SELECT id, rota, origem, destino, ida, volta, companhia, valor_pago, media_da_epoca, comprado_em, compromisso_id,
                   agenda_origem, agenda_destino, agenda_ida, agenda_volta,
                   compromisso_id IS NOT NULL AND comprado_por = :pessoa AS na_minha_agenda
            FROM passagens.compra""";

    private final NamedParameterJdbcTemplate jdbc;

    public record NovaCompra(long rotaId, String rota, CompraInput dados, Integer media, Long pessoaId, Instant em) {
    }

    public List<CompraDePassagem> todas(Long pessoaId) {
        return jdbc.query(COMPRAS + " ORDER BY comprado_em DESC, id DESC", new MapSqlParameterSource("pessoa", pessoaId),
                (rs, _) -> compra(rs));
    }

    public Optional<CompraDePassagem> buscar(long id, Long pessoaId) {
        return jdbc.query(COMPRAS + " WHERE id = :id", new MapSqlParameterSource("pessoa", pessoaId).addValue("id", id),
                (rs, _) -> compra(rs)).stream().findFirst();
    }

    public Long inserir(NovaCompra nova) {
        return jdbc.queryForObject("""
                INSERT INTO passagens.compra (rota_id, rota, origem, destino, ida, volta, companhia, valor_pago, media_da_epoca,
                                              comprado_por, comprado_em)
                VALUES (:rotaId, :rota, :origem, :destino, :ida, :volta, :companhia, :valor, :media, :pessoa, :em)
                RETURNING id""", parametros(nova.dados(), nova.media())
                .addValue("rotaId", nova.rotaId()).addValue("rota", nova.rota())
                .addValue("pessoa", nova.pessoaId()).addValue("em", nova.em().atOffset(ZoneOffset.UTC)), Long.class);
    }

    public void atualizar(long id, CompraInput dados, Integer media) {
        jdbc.update("""
                UPDATE passagens.compra
                SET origem = :origem, destino = :destino, ida = :ida, volta = :volta, companhia = :companhia,
                    valor_pago = :valor, media_da_epoca = :media
                WHERE id = :id""", parametros(dados, media).addValue("id", id));
    }

    void ligarCompromisso(long id, UUID compromissoId, Viagem marcada) {
        jdbc.update("""
                UPDATE passagens.compra
                SET compromisso_id = :compromisso, agenda_origem = :origem, agenda_destino = :destino, agenda_ida = :ida,
                    agenda_volta = :volta
                WHERE id = :id""", new MapSqlParameterSource("id", id).addValue("compromisso", compromissoId)
                .addValue("origem", marcada.origem()).addValue("destino", marcada.destino())
                .addValue("ida", marcada.ida()).addValue("volta", marcada.volta()));
    }

    public void remover(long id) {
        jdbc.update("DELETE FROM passagens.compra WHERE id = :id", new MapSqlParameterSource("id", id));
    }

    private static MapSqlParameterSource parametros(CompraInput dados, Integer media) {
        return new MapSqlParameterSource("origem", dados.origem()).addValue("destino", dados.destino())
                .addValue("ida", dados.ida()).addValue("volta", dados.volta()).addValue("companhia", dados.companhia())
                .addValue("valor", dados.valorPago()).addValue("media", media);
    }

    private static CompraDePassagem compra(ResultSet rs) throws SQLException {
        return new CompraDePassagem(rs.getLong("id"), rs.getString("rota"), rs.getString("origem"), rs.getString("destino"),
                rs.getObject("ida", LocalDate.class), rs.getObject("volta", LocalDate.class), rs.getString("companhia"),
                rs.getBigDecimal("valor_pago"), rs.getObject("media_da_epoca", Integer.class),
                rs.getObject("comprado_em", OffsetDateTime.class), rs.getBoolean("na_minha_agenda"),
                rs.getObject("compromisso_id", UUID.class),
                new Viagem(rs.getString("agenda_origem"), rs.getString("agenda_destino"),
                        rs.getObject("agenda_ida", LocalDate.class), rs.getObject("agenda_volta", LocalDate.class)));
    }
}

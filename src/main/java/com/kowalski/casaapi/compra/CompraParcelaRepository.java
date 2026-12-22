package com.kowalski.casaapi.compra;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface CompraParcelaRepository extends JpaRepository<CompraParcela, UUID> {
    @Query("""
            SELECT cp FROM CompraParcela cp
            JOIN FETCH cp.compra c
            JOIN FETCH c.pessoa p
            JOIN FETCH c.tipoLancamento t
            LEFT JOIN FETCH c.categoria
            WHERE cp.dataParcela >= :inicio AND cp.dataParcela < :fim
            AND upper(p.nome) = upper(:pessoa)
            ORDER BY c.dataCadastro DESC
            """)
    List<CompraParcela> buscarPorPeriodo(LocalDate inicio, LocalDate fim, String pessoa);

    @Query("""
            SELECT cp FROM CompraParcela cp
            JOIN FETCH cp.compra c
            JOIN FETCH c.pessoa p
            JOIN FETCH c.tipoLancamento t
            LEFT JOIN FETCH c.categoria
            WHERE cp.dataParcela >= :inicio AND cp.dataParcela < :fim
            AND upper(p.nome) = upper(:pessoa)
            AND upper(t.nome) = upper(:cartao)
            ORDER BY c.dataCadastro DESC
            """)
    List<CompraParcela> buscarPorPeriodoECartao(LocalDate inicio, LocalDate fim, String pessoa, String cartao);

    @Query("""
            SELECT new com.kowalski.casaapi.compra.TotalDoCartaoNoMes(
                extract(year from cp.dataParcela), extract(month from cp.dataParcela),
                t.id, t.nome, t.diaVencimento, sum(cp.valorParcela))
            FROM CompraParcela cp JOIN cp.compra c JOIN c.tipoLancamento t
            WHERE c.pessoa.id = :pessoaId
              AND cp.dataParcela >= :inicio AND cp.dataParcela < :fim
            GROUP BY extract(year from cp.dataParcela), extract(month from cp.dataParcela), t.id, t.nome, t.diaVencimento
            ORDER BY extract(year from cp.dataParcela), extract(month from cp.dataParcela), t.nome
            """)
    List<TotalDoCartaoNoMes> totaisPorCartaoEMes(Long pessoaId, LocalDate inicio, LocalDate fim);

    @Query("""
            SELECT new com.kowalski.casaapi.compra.TotalDoCartaoNoMes(
                extract(year from cp.dataParcela), extract(month from cp.dataParcela),
                t.id, t.nome, t.diaVencimento, sum(cp.valorParcela))
            FROM CompraParcela cp JOIN cp.compra c JOIN c.tipoLancamento t
            WHERE cp.dataParcela >= :inicio
            GROUP BY extract(year from cp.dataParcela), extract(month from cp.dataParcela), t.id, t.nome, t.diaVencimento
            ORDER BY extract(year from cp.dataParcela), extract(month from cp.dataParcela), t.nome
            """)
    List<TotalDoCartaoNoMes> totaisDeTodosOsCartoesDesde(LocalDate inicio);

    @Query("""
            SELECT new com.kowalski.casaapi.compra.ParcelaDaFatura(
                c.id, c.nomeProduto, p.nome, c.dataCompra, cp.dataParcela, cp.numeroParcela, c.numeroParcelas, cp.valorParcela)
            FROM CompraParcela cp JOIN cp.compra c JOIN c.pessoa p
            WHERE c.tipoLancamento.id = :cartaoId
            ORDER BY cp.dataParcela DESC, c.dataCompra DESC, c.nomeProduto
            """)
    List<ParcelaDaFatura> parcelasDoCartao(UUID cartaoId);

    @Query("""
            SELECT count(cp) > 0 FROM CompraParcela cp JOIN cp.compra c
            WHERE c.pessoa.id = :pessoaId AND c.tipoLancamento.id = :cartaoId
              AND cp.dataParcela >= :inicio AND cp.dataParcela < :fim
            """)
    boolean temParcelaNoCartao(Long pessoaId, UUID cartaoId, LocalDate inicio, LocalDate fim);

    @Modifying(flushAutomatically = true)
    @Query("delete from CompraParcela cp where cp.compra.id = :compraId")
    void apagarParcelasDaCompra(UUID compraId);
}

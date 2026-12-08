package com.kowalski.casaapi.conta;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface ContaLancamentoRepository extends JpaRepository<ContaLancamento, UUID> {

    @Query("""
            select l from ContaLancamento l join fetch l.conta
            where l.conta.id in :contas and l.competencia between :de and :ate
            order by l.competencia, l.vencimento, l.conta.descricao
            """)
    List<ContaLancamento> doPeriodo(@Param("contas") Collection<UUID> contas, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    List<ContaLancamento> findByContaIdOrderByCompetencia(UUID conta);

    @Modifying
    @Query(nativeQuery = true, value = """
            insert into conta_lancamento (conta_id, competencia, numero_parcela, vencimento, valor, valor_estimado)
            values (:conta, :competencia, :numeroParcela, :vencimento, :valor, :valorEstimado)
            on conflict (conta_id, competencia) do nothing
            """)
    int inserirSeNaoExistir(@Param("conta") UUID conta, @Param("competencia") LocalDate competencia,
                            @Param("numeroParcela") Integer numeroParcela, @Param("vencimento") LocalDate vencimento,
                            @Param("valor") BigDecimal valor, @Param("valorEstimado") boolean valorEstimado);

    default void inserirSeNaoExistir(ContaLancamento lancamento) {
        inserirSeNaoExistir(lancamento.getConta().getId(), lancamento.getCompetencia(), lancamento.getNumeroParcela(),
                lancamento.getVencimento(), lancamento.getValor(), lancamento.isValorEstimado());
    }

    @Query("""
            select new com.kowalski.casaapi.conta.ValorReal(l.conta.id, l.competencia, l.valor)
            from ContaLancamento l
            where l.conta.id in :contas and l.competencia < :antes and l.valorEstimado = false
            """)
    List<ValorReal> valoresReais(@Param("contas") Collection<UUID> contas, @Param("antes") LocalDate antes);

    @Modifying
    @Query("delete from ContaLancamento l where l.conta.id = :conta and l.paga = false and l.competencia >= :aPartirDe")
    int removerNaoPagosAPartirDe(@Param("conta") UUID conta, @Param("aPartirDe") LocalDate aPartirDe);

    @Modifying
    @Query("""
            delete from ContaLancamento l
            where l.conta.id = :conta and l.paga = false and l.baixaManual = false and l.competencia >= :aPartirDe
              and (l.valorEstimado = true or :manterValorInformado = false)
            """)
    int removerGeradosAPartirDe(@Param("conta") UUID conta, @Param("aPartirDe") LocalDate aPartirDe,
                                @Param("manterValorInformado") boolean manterValorInformado);

    @Modifying
    @Query("""
            delete from ContaLancamento l
            where l.conta.id = :conta and l.paga = false
              and (l.competencia < :inicio or l.competencia > :fim)
            """)
    int removerNaoPagosForaDoPeriodo(@Param("conta") UUID conta, @Param("inicio") LocalDate inicio, @Param("fim") LocalDate fim);

    @Modifying
    @Query("""
            update ContaLancamento l set l.valor = :valor
            where l.conta.id = :conta and l.competencia > :depoisDe and l.valorEstimado = true and l.paga = false
            """)
    int atualizarEstimativasDepoisDe(@Param("conta") UUID conta, @Param("depoisDe") LocalDate depoisDe,
                                     @Param("valor") BigDecimal valor);
}

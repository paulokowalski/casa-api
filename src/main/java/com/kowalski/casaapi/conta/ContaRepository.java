package com.kowalski.casaapi.conta;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface ContaRepository extends JpaRepository<Conta, UUID> {

    @Query("""
            select c from Conta c join fetch c.pessoa left join fetch c.categoria
            where c.pessoa.id = :pessoaId
            order by c.descricao
            """)
    List<Conta> findByPessoaIdOrderByDescricaoAsc(@Param("pessoaId") Long pessoaId);

    @Query("""
            select c from Conta c join fetch c.pessoa left join fetch c.categoria
            where c.pessoa.id = :pessoaId
              and c.competenciaInicio <= :ate
              and (c.competenciaFim is null or c.competenciaFim >= :de)
            """)
    List<Conta> ativasNoPeriodo(@Param("pessoaId") Long pessoaId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);
}

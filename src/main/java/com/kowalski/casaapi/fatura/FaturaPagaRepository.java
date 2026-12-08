package com.kowalski.casaapi.fatura;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface FaturaPagaRepository extends JpaRepository<FaturaPaga, FaturaPaga.Id> {

    List<FaturaPaga> findByIdPessoaIdAndIdCompetenciaBetween(Long pessoaId, LocalDate de, LocalDate ate);
}

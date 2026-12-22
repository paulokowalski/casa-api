package com.kowalski.casaapi.compra;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface FaturaPagaDoCartaoRepository extends JpaRepository<FaturaPagaDoCartao, FaturaPagaDoCartao.Id> {

    List<FaturaPagaDoCartao> findAllByIdCartaoId(UUID cartaoId);

    List<FaturaPagaDoCartao> findAllByIdCartaoIdInAndIdCompetenciaBetween(Collection<UUID> cartoes, LocalDate de, LocalDate ate);

    List<FaturaPagaDoCartao> findAllByIdCompetenciaGreaterThanEqual(LocalDate de);
}

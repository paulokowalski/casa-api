package com.kowalski.casaapi.compra;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FaturaPagaDoCartaoRepository extends JpaRepository<FaturaPagaDoCartao, FaturaPagaDoCartao.Id> {

    List<FaturaPagaDoCartao> findAllByIdCartaoId(UUID cartaoId);
}

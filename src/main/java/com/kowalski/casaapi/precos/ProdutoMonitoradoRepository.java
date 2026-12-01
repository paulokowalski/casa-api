package com.kowalski.casaapi.precos;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProdutoMonitoradoRepository extends JpaRepository<ProdutoMonitorado, Long> {

    List<ProdutoMonitorado> findAllByOrderByAtivoDescNomeAsc();

    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);
}

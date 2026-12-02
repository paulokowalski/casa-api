package com.kowalski.casaapi.orcamento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface OrcamentoCartaoMensalRepository extends JpaRepository<OrcamentoCartaoMensal, OrcamentoCartaoMensal.Id> {

    Optional<OrcamentoCartaoMensal> findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(
            Long pessoaId, LocalDate competencia);
}

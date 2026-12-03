package com.kowalski.casaapi.agenda;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface CompromissoRepository extends JpaRepository<Compromisso, UUID> {

    List<Compromisso> findByPessoaIdAndDataBetweenOrderByDataAscHoraAsc(Long pessoaId, LocalDate de, LocalDate ate);
}

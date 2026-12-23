package com.kowalski.casaapi.crescimento.consulta;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsultaMarcadaRepository extends JpaRepository<ConsultaMarcada, UUID> {

    List<ConsultaMarcada> findByCriancaIdAndRegistroIdIsNullOrderByDataAscHoraAsc(UUID criancaId);

    List<ConsultaMarcada> findByCriancaIdAndDataBetweenOrderByDataAscHoraAsc(UUID criancaId, LocalDate de, LocalDate ate);

    Optional<ConsultaMarcada> findFirstByOrigemIdAndRegistroIdIsNull(UUID origemId);

    List<ConsultaMarcada> findByRegistroId(UUID registroId);
}

package com.kowalski.casaapi.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface EventoGoogleRepository extends JpaRepository<EventoGoogleSalvo, EventoGoogleSalvo.Id> {

    List<EventoGoogleSalvo> findByIdPessoaIdAndDataBetweenOrderByDataAscHoraAsc(Long pessoaId, LocalDate de, LocalDate ate);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EventoGoogleSalvo e where e.id.pessoaId = :pessoaId")
    int apagarDaPessoa(Long pessoaId);
}

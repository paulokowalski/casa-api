package com.kowalski.casaapi.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface EventoGoogleRepository extends JpaRepository<EventoGoogleSalvo, EventoGoogleSalvo.Id> {

    @Query("""
            SELECT e FROM EventoGoogleSalvo e
            WHERE e.id.pessoaId = :pessoaId AND e.data <= :ate AND coalesce(e.dataFim, e.data) >= :de
            ORDER BY e.data, e.hora
            """)
    List<EventoGoogleSalvo> queTocamOPeriodo(Long pessoaId, LocalDate de, LocalDate ate);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EventoGoogleSalvo e where e.id.pessoaId = :pessoaId")
    int apagarDaPessoa(Long pessoaId);
}

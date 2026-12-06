package com.kowalski.casaapi.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface CompromissoRepository extends JpaRepository<Compromisso, UUID> {

    @Query("""
            SELECT c FROM Compromisso c
            WHERE c.pessoaId = :pessoaId AND c.data <= :ate
              AND (coalesce(c.dataFim, c.data) >= :de
                   OR (c.repeticao <> com.kowalski.casaapi.agenda.Repeticao.NAO
                       AND (c.repetirAte IS NULL OR c.repetirAte >= :de)))
            ORDER BY c.data, c.hora
            """)
    List<Compromisso> queTocamOPeriodo(Long pessoaId, LocalDate de, LocalDate ate);
}

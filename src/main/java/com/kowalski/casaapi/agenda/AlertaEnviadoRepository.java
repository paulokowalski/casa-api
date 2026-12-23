package com.kowalski.casaapi.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

public interface AlertaEnviadoRepository extends JpaRepository<AlertaEnviado, AlertaEnviado.Id> {

    @Modifying
    @Query("delete from AlertaEnviado a where a.enviadoEm < :antes and a.id.chave not like :guardadas")
    int apagarAntesDe(Instant antes, String guardadas);
}

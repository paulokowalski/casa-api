package com.kowalski.casaapi.crescimento.consulta;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PerguntaDaConsultaRepository extends JpaRepository<PerguntaDaConsulta, UUID> {

    List<PerguntaDaConsulta> findByCriancaIdOrderByCriadoEm(UUID criancaId);
}

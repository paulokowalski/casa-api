package com.kowalski.casaapi.veiculo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CuidadoFeitoRepository extends JpaRepository<CuidadoFeito, UUID> {

    List<CuidadoFeito> findAllByCuidadoIdInOrderByDataDescCriadoEmDesc(Collection<UUID> cuidados);

    Optional<CuidadoFeito> findByIdAndCuidadoId(UUID id, UUID cuidadoId);
}

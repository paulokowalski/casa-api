package com.kowalski.casaapi.veiculo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CuidadoRepository extends JpaRepository<Cuidado, UUID> {

    List<Cuidado> findAllByVeiculoIdIn(Collection<UUID> veiculos);

    Optional<Cuidado> findByIdAndVeiculoId(UUID id, UUID veiculoId);
}

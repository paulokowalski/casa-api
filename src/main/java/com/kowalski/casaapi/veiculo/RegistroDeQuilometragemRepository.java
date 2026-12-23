package com.kowalski.casaapi.veiculo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RegistroDeQuilometragemRepository extends JpaRepository<RegistroDeQuilometragem, UUID> {

    List<RegistroDeQuilometragem> findAllByVeiculoIdInOrderByCriadoEmAsc(Collection<UUID> veiculos);
}

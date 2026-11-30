package com.kowalski.casaapi.veiculo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VeiculoRepository extends JpaRepository<Veiculo, UUID> {

    List<Veiculo> findAllByOrderByApelidoAsc();

    boolean existsByCodigoFipe(String codigoFipe);

    boolean existsByCodigoFipeAndIdNot(String codigoFipe, UUID id);
}

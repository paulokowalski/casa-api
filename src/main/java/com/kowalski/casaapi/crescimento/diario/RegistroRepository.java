package com.kowalski.casaapi.crescimento.diario;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RegistroRepository extends JpaRepository<Registro, UUID> {

    List<Registro> findByCriancaIdOrderByDataDescCriadoEmDesc(UUID criancaId);

    Optional<Registro> findByCriancaIdAndAlbumChave(UUID criancaId, String albumChave);

    List<Registro> findByCriancaIdAndAlbumChaveNotNull(UUID criancaId);
}

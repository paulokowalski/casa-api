package com.kowalski.casaapi.pessoa;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PessoaRepository extends JpaRepository<Pessoa, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pessoa p where p.id = :id")
    Optional<Pessoa> buscarParaAlterar(Long id);

    Optional<Pessoa> findByEmailIgnoreCase(String email);

    Optional<Pessoa> findByNomeIgnoreCase(String nome);

    List<Pessoa> findByAtivoTrueAndTelegramChatIdNotNull();
}

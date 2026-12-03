package com.kowalski.casaapi.pessoa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PessoaRepository extends JpaRepository<Pessoa, Long> {

    Optional<Pessoa> findByEmailIgnoreCase(String email);

    Optional<Pessoa> findByNomeIgnoreCase(String nome);

    List<Pessoa> findByAtivoTrueAndTelegramChatIdNotNull();
}

package com.kowalski.casaapi.agenda;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ItemEnviadoGoogleRepository extends JpaRepository<ItemEnviadoGoogle, ItemEnviadoGoogle.Id> {

    List<ItemEnviadoGoogle> findByIdPessoaId(Long pessoaId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ItemEnviadoGoogle i where i.id.pessoaId = :pessoaId")
    int apagarDaPessoa(Long pessoaId);
}

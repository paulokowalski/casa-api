package com.kowalski.casaapi.compra;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CompraRepository extends JpaRepository<Compra, UUID> {

    long countByTipoLancamentoId(UUID cartaoId);

    @Query("select new com.kowalski.casaapi.compra.ComprasDoCartao(c.tipoLancamento.id, count(c)) from Compra c group by c.tipoLancamento.id")
    List<ComprasDoCartao> quantidadePorCartao();

    List<Compra> findByDivisaoId(UUID divisaoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Compra c where c.id = :id")
    Optional<Compra> buscarParaAlterar(UUID id);


    String REGISTRO = """
            SELECT new com.kowalski.casaapi.compra.CompraRegistroResponse(
                c.id, c.nomeProduto, c.valorProduto, c.dataCompra, c.primeiraFatura, c.numeroParcelas,
                upper(p.nome), t.nome, c.dataCadastro, upper(cp.nome))
            FROM Compra c JOIN c.pessoa p JOIN c.tipoLancamento t LEFT JOIN c.cadastradaPor cp
            """;

    String ORDEM = " ORDER BY c.dataCompra DESC, c.id";

    @Query(REGISTRO + ORDEM)
    List<CompraRegistroResponse> listarRegistros();

    @Query(REGISTRO + " WHERE upper(p.nome) = upper(:pessoa) " + ORDEM)
    List<CompraRegistroResponse> listarRegistrosDaPessoa(String pessoa);

    @Query(REGISTRO + " WHERE upper(t.nome) = upper(:cartao) " + ORDEM)
    List<CompraRegistroResponse> listarRegistrosDoCartao(String cartao);

    @Query(REGISTRO + " WHERE upper(p.nome) = upper(:pessoa) AND upper(t.nome) = upper(:cartao) " + ORDEM)
    List<CompraRegistroResponse> listarRegistrosDaPessoaECartao(String pessoa, String cartao);
}

package com.kowalski.casaapi.carro;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CarroRepository extends JpaRepository<Carro, UUID> {

    @Query("""
            select new com.kowalski.casaapi.carro.CarroResponse(
                carro.id, carro.codigoVeiculo, carro.mesReferencia, carro.marca, carro.modelo, carro.ano, carro.valor)
            from Carro carro
            where carro.codigoVeiculo = :codigoVeiculo
            order by carro.mes nulls last, carro.mesReferencia
            """)
    List<CarroResponse> historicoDoVeiculo(String codigoVeiculo);

    @Query("""
            select new com.kowalski.casaapi.carro.ValorRegistrado(
                carro.codigoVeiculo, carro.anoModelo, carro.ano, carro.mesReferencia, carro.valor)
            from Carro carro
            where carro.codigoVeiculo in :codigosVeiculo
            order by carro.codigoVeiculo, carro.mes nulls last, carro.mesReferencia
            """)
    List<ValorRegistrado> historicoDosVeiculos(Collection<String> codigosVeiculo);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO monitoramento.carro (codigo_veiculo, ano_modelo, mes_referencia, combustivel, marca, modelo, ano, valor)
            SELECT :codigoVeiculo, :anoModelo, :mesReferencia, :combustivel, :marca, :modelo, :ano, :valor
            WHERE NOT EXISTS (
                SELECT 1 FROM monitoramento.carro c
                WHERE c.codigo_veiculo = :codigoVeiculo AND c.mes_referencia = :mesReferencia
                  AND (c.ano_modelo = :anoModelo OR (c.ano_modelo IS NULL AND c.ano = :ano)))
            ON CONFLICT DO NOTHING
            """)
    int registrarSeNovo(String codigoVeiculo, String anoModelo, String mesReferencia, String combustivel, String marca,
                        String modelo, String ano, BigDecimal valor);
}

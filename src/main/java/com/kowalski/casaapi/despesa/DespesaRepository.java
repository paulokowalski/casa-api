package com.kowalski.casaapi.despesa;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class DespesaRepository {

    private static final String TOTAIS_POR_MES = """
            select new com.kowalski.casaapi.despesa.TotaisDoMes(
                extract(month from cp.dataParcela),
                sum(cp.valorParcela),
                sum(case when c.numeroParcelas > 1 then cp.valorParcela else 0 end),
                sum(case when cp.numeroParcela = 1 and c.numeroParcelas = 1 and cp.valorParcela > 0 then cp.valorParcela else 0 end))
            from CompraParcela cp
            join cp.compra c
            join c.pessoa p
            where upper(p.nome) = upper(:nomePessoa)
              and cp.dataParcela >= :inicio and cp.dataParcela < :fim
            group by extract(month from cp.dataParcela)
            order by extract(month from cp.dataParcela)
            """;

    private final EntityManager entityManager;

    List<TotaisDoMes> totaisPorMes(String nomePessoa, int ano) {
        LocalDate inicio = LocalDate.of(ano, 1, 1);
        return entityManager.createQuery(TOTAIS_POR_MES, TotaisDoMes.class)
                .setParameter("nomePessoa", nomePessoa)
                .setParameter("inicio", inicio)
                .setParameter("fim", inicio.plusYears(1))
                .getResultList();
    }
}

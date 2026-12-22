package com.kowalski.casaapi.filtro;

import com.kowalski.casaapi.comum.Competencias;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class FiltroRepository {

    private static final String PARCELAS_DO_DONO_OU_TODAS_SEM_DONO = """
            from compra_parcela cp join compra c on c.id = cp.compra_id
            where (cast(:donoId as bigint) is null or c.pessoa_id = :donoId)
            """;

    private final EntityManager entityManager;

    public List<FiltroResponse> categorias() {
        return pares(" SELECT id, nome FROM categorias ORDER BY nome ", Map.of());
    }

    public List<FiltroResponse> anos(Long donoId) {
        return pares("select distinct cast(tb01.ano as text), cast(tb01.ano as text) from ("
                        + " select distinct DATE_PART('YEAR', cp.data) ano " + PARCELAS_DO_DONO_OU_TODAS_SEM_DONO
                        + ") tb01 order by cast(tb01.ano as text) desc",
                Collections.singletonMap("donoId", donoId));
    }

    public List<FiltroResponse> meses(String ano, Long donoId) {
        LocalDate inicio = Competencias.inicioDoAno(ano);
        var parametros = new HashMap<String, Object>(Map.of("inicio", inicio, "fim", inicio.plusYears(1)));
        parametros.put("donoId", donoId);
        return pares("select distinct cast(tb01.mes as text), cast(tb01.mes as text) from ("
                        + " select distinct DATE_PART('MONTH', cp.data) mes " + PARCELAS_DO_DONO_OU_TODAS_SEM_DONO
                        + " and cp.data >= :inicio and cp.data < :fim"
                        + ") tb01 order by cast(tb01.mes as text) asc",
                parametros).stream()
                .map(par -> Integer.parseInt(par.codigo()))
                .sorted(Comparator.naturalOrder())
                .map(mes -> new FiltroResponse("%02d".formatted(mes), Meses.values()[mes].toString()))
                .toList();
    }

    public List<FiltroResponse> pessoas(String ano, String mes) {
        LocalDate inicio = Competencias.de(ano, mes);
        return pares("""
                        select distinct upper(p.nome), upper(p.nome) from compra c
                        join pessoa p on p.id = c.pessoa_id
                        join compra_parcela cp on cp.compra_id = c.id
                        where cp.data >= :inicio and cp.data < :fim
                        """,
                Map.of("inicio", inicio, "fim", inicio.plusMonths(1)));
    }

    public List<FiltroResponse> cartoes(String ano, String mes, String pessoa) {
        LocalDate inicio = Competencias.de(ano, mes);
        return pares("""
                        select distinct t.nome, t.nome from compra c
                        join tipo_lancamento t on t.id = c.cartao_id
                        join pessoa p on p.id = c.pessoa_id
                        join compra_parcela cp on cp.compra_id = c.id
                        where cp.data >= :inicio and cp.data < :fim
                        AND upper(p.nome) = upper(:pessoa)
                        """,
                Map.of("inicio", inicio, "fim", inicio.plusMonths(1), "pessoa", pessoa));
    }

    public List<TipoDeLancamentoResponse> tiposDeLancamento() {
        @SuppressWarnings("unchecked")
        List<Tuple> linhas = entityManager.createNativeQuery(
                "select id, nome, dia_fechamento, dia_vencimento from tipo_lancamento order by nome", Tuple.class).getResultList();
        return linhas.stream()
                .map(linha -> new TipoDeLancamentoResponse(String.valueOf(linha.get(0)), linha.get(1, String.class),
                        linha.get(2, Integer.class), linha.get(3, Integer.class)))
                .toList();
    }

    private List<FiltroResponse> pares(String sql, Map<String, Object> parametros) {
        var consulta = entityManager.createNativeQuery(sql, Tuple.class);
        parametros.forEach(consulta::setParameter);
        @SuppressWarnings("unchecked")
        List<Tuple> linhas = consulta.getResultList();
        return linhas.stream()
                .map(linha -> new FiltroResponse(String.valueOf(linha.get(0)), linha.get(1, String.class)))
                .toList();
    }
}

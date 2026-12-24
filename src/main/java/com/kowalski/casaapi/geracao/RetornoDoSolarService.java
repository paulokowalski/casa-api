package com.kowalski.casaapi.geracao;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.IntStream;

import static java.util.stream.Collectors.toMap;

@Service
@RequiredArgsConstructor
public class RetornoDoSolarService {

    @Schema(description = "Custo e data da instalação do sistema solar da casa")
    public record Sistema(
            @Schema(description = "Quanto o sistema custou, em reais; vazio = não informado", example = "25000.00") BigDecimal custo,
            @Schema(description = "Dia da instalação; vazio = não informado", example = "2025-11-10") LocalDate instaladoEm) {
    }

    static final int ANOS_SEM_DATA_DA_INSTALACAO = 10;

    private static final Sistema VAZIO = new Sistema(null, null);

    private final SistemaSolarRepository sistemas;
    private final GeracaoService geracao;
    private final TarifaEnergiaService tarifas;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public Sistema sistema() {
        return sistemas.findById(SistemaSolar.ID).map(RetornoDoSolarService::de).orElse(VAZIO);
    }

    @Transactional
    public Sistema salvar(Sistema dados) {
        Sistema pedido = dados == null ? VAZIO : dados;
        SistemaSolar sistema = sistemas.findById(SistemaSolar.ID).orElseGet(SistemaSolar::novo);
        sistema.definir(pedido.custo(), pedido.instaladoEm(), LocalDate.now(relogio));
        return de(sistemas.save(sistema));
    }

    public RetornoDoSolar.RetornoSolar retorno(int ano, int mes) {
        YearMonth escolhido = YearMonth.of(ano, mes);
        YearMonth hoje = YearMonth.now(relogio);
        Sistema sistema = sistema();
        Optional<BigDecimal> tarifa = Optional.ofNullable(tarifas.doUsuario().reaisPorKwh());
        Map<Integer, List<GeracaoMesAnoResponse>> anos = new HashMap<>();
        Function<Integer, List<GeracaoMesAnoResponse>> ler = a -> anos.computeIfAbsent(a, geracao::doAno);
        SortedMap<YearMonth, Double> historico = porMes(anosDoHistorico(hoje, sistema, ler).stream().map(ler).toList());
        SortedMap<YearMonth, Double> meses = new TreeMap<>(historico);
        meses.putAll(porMes(List.of(ler.apply(escolhido.getYear()), ler.apply(escolhido.getYear() - 1))));
        return RetornoDoSolar.calcular(hoje, escolhido, tarifa, sistema, historico, meses);
    }

    private static List<Integer> anosDoHistorico(YearMonth hoje, Sistema sistema,
                                                 Function<Integer, List<GeracaoMesAnoResponse>> ler) {
        int anoAtual = hoje.getYear();
        if (sistema.instaladoEm() != null)
            return IntStream.rangeClosed(sistema.instaladoEm().getYear(), anoAtual).boxed().toList();
        List<Integer> comGeracao = new ArrayList<>();
        for (int a = anoAtual; a > anoAtual - ANOS_SEM_DATA_DA_INSTALACAO; a--) {
            if (!ler.apply(a).isEmpty()) comGeracao.add(a);
            else if (a != anoAtual) break;
        }
        return comGeracao;
    }

    private static SortedMap<YearMonth, Double> porMes(List<List<GeracaoMesAnoResponse>> anos) {
        return anos.stream().flatMap(List::stream)
                .collect(toMap(m -> YearMonth.of(m.year().getValue(), m.month()), GeracaoMesAnoResponse::value,
                        (_, depois) -> depois, TreeMap::new));
    }

    private static Sistema de(SistemaSolar sistema) {
        return new Sistema(sistema.getCusto(), sistema.getInstaladoEm());
    }
}

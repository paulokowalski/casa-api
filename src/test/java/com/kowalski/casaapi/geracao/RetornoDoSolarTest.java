package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.RetornoDoSolar.RetornoSolar;
import com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RetornoDoSolarTest {

    static final YearMonth HOJE = YearMonth.of(2026, 12);
    static final Optional<BigDecimal> TARIFA = Optional.of(new BigDecimal("1.00"));
    static final Sistema SEM_SISTEMA = new Sistema(null, null);

    static SortedMap<YearMonth, Double> mesesDe(YearMonth primeiro, YearMonth ultimo, double kwh) {
        SortedMap<YearMonth, Double> meses = new TreeMap<>();
        for (YearMonth m = primeiro; !m.isAfter(ultimo); m = m.plusMonths(1)) meses.put(m, kwh);
        return meses;
    }

    static RetornoSolar calcular(Optional<BigDecimal> tarifa, Sistema sistema, SortedMap<YearMonth, Double> meses) {
        return RetornoDoSolar.calcular(HOJE, HOJE, tarifa, sistema, meses, meses);
    }

    @Test
    void economiaEKwhVezesTarifa() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2026, 1), HOJE, 500);
        meses.put(HOJE, 312.345);

        RetornoSolar r = RetornoDoSolar.calcular(HOJE, HOJE, Optional.of(new BigDecimal("0.95")), SEM_SISTEMA, meses, meses);

        assertThat(r.tarifa()).isEqualByComparingTo("0.95");
        assertThat(r.kwhDoMes()).isEqualTo(312.345);
        assertThat(r.economiaDoMes()).isEqualByComparingTo("296.73");
        assertThat(r.kwhDoAno()).isCloseTo(11 * 500 + 312.345, within(0.001));
        assertThat(r.economiaDoAno()).isEqualByComparingTo("5521.73");
    }

    @Test
    void mesEscolhidoDeOutroAnoUsaAqueleAno() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2025, 1), HOJE, 100);

        RetornoSolar r = RetornoDoSolar.calcular(HOJE, YearMonth.of(2025, 3), TARIFA, SEM_SISTEMA, meses, meses);

        assertThat(r.kwhDoMes()).isEqualTo(100);
        assertThat(r.kwhDoAno()).isEqualTo(1200);
    }

    @Test
    void mesmoMesDoAnoPassado() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2025, 12), HOJE, 100);
        meses.put(YearMonth.of(2025, 12), 420.0);

        assertThat(calcular(TARIFA, SEM_SISTEMA, meses).kwhDoMesNoAnoPassado()).isEqualTo(420.0);
    }

    @Test
    void semOMesmoMesDoAnoPassadoNaoCompara() {
        assertThat(calcular(TARIFA, SEM_SISTEMA, mesesDe(YearMonth.of(2026, 6), HOJE, 100)).kwhDoMesNoAnoPassado()).isNull();
    }

    @Test
    void semTarifaNaoHaEconomiaNemRetorno() {
        RetornoSolar r = calcular(Optional.empty(), new Sistema(new BigDecimal("1000"), null), mesesDe(YearMonth.of(2026, 1), HOJE, 100));

        assertThat(r.tarifa()).isNull();
        assertThat(r.kwhDoMes()).isEqualTo(100);
        assertThat(r.economiaDoMes()).isNull();
        assertThat(r.economiaDoAno()).isNull();
        assertThat(r.economiaDesdeAInstalacao()).isNull();
        assertThat(r.devolvido()).isNull();
        assertThat(r.mesesParaPagar()).isNull();
    }

    @Test
    void mesesAntesDaInstalacaoFicamFora() {
        Sistema sistema = new Sistema(null, LocalDate.of(2026, 3, 20));

        RetornoSolar r = calcular(TARIFA, sistema, mesesDe(YearMonth.of(2025, 1), HOJE, 100));

        assertThat(r.desde()).isEqualTo(YearMonth.of(2026, 3));
        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(1000);
        assertThat(r.economiaDesdeAInstalacao()).isEqualByComparingTo("1000.00");
    }

    @Test
    void semDataComecaNoPrimeiroMesComGeracao() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2025, 1), HOJE, 100);
        meses.put(YearMonth.of(2025, 1), 0.0);

        RetornoSolar r = calcular(TARIFA, SEM_SISTEMA, meses);

        assertThat(r.desde()).isEqualTo(YearMonth.of(2025, 2));
        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(2300);
    }

    @Test
    void semGeracaoNenhumaNaoHaDesdeNemMeses() {
        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("1000"), null), new TreeMap<>());

        assertThat(r.desde()).isNull();
        assertThat(r.kwhDesdeAInstalacao()).isZero();
        assertThat(r.economiaDesdeAInstalacao()).isEqualByComparingTo("0");
        assertThat(r.devolvido()).isZero();
        assertThat(r.mesesParaPagar()).isNull();
    }

    @Test
    void devolvidoEAFracaoDoCusto() {
        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("4000"), LocalDate.of(2026, 3, 1)),
                mesesDe(YearMonth.of(2026, 3), HOJE, 100));

        assertThat(r.custo()).isEqualByComparingTo("4000");
        assertThat(r.devolvido()).isEqualTo(0.25);
    }

    @Test
    void faltamMesesArredondaParaCimaPelaMediaDosMesesCompletos() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2026, 9), HOJE, 300);
        meses.put(HOJE, 50.0);

        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("2000"), null), meses);

        assertThat(r.economiaDesdeAInstalacao()).isEqualByComparingTo("950.00");
        assertThat(r.mesesParaPagar()).isEqualTo(4);
    }

    @Test
    void mediaUsaSoOs12UltimosMesesCompletos() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2024, 1), HOJE, 100);
        for (YearMonth m = YearMonth.of(2024, 1); m.isBefore(HOJE.minusMonths(12)); m = m.plusMonths(1)) meses.put(m, 1000.0);

        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("100000"), null), meses);

        double economia = 23 * 1000 + 12 * 100 + 100;
        assertThat(r.mesesParaPagar()).isEqualTo((int) Math.ceil((100000 - economia) / 100));
    }

    @Test
    void semMesCompletoNaoHaPrevisaoDeMeses() {
        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("1000"), LocalDate.of(2026, 12, 1)),
                mesesDe(HOJE, HOJE, 100));

        assertThat(r.devolvido()).isEqualTo(0.1);
        assertThat(r.mesesParaPagar()).isNull();
    }

    @Test
    void jaSePagouDiz0() {
        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("1000"), null), mesesDe(YearMonth.of(2026, 1), HOJE, 100));

        assertThat(r.devolvido()).isEqualTo(1.2);
        assertThat(r.mesesParaPagar()).isZero();
    }

    @Test
    void economiaIgualAoCustoJaSePagou() {
        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("1200"), null), mesesDe(YearMonth.of(2026, 1), HOJE, 100));

        assertThat(r.mesesParaPagar()).isZero();
    }

    @Test
    void semCustoNaoHaRetorno() {
        RetornoSolar r = calcular(TARIFA, SEM_SISTEMA, mesesDe(YearMonth.of(2026, 1), HOJE, 100));

        assertThat(r.custo()).isNull();
        assertThat(r.devolvido()).isNull();
        assertThat(r.mesesParaPagar()).isNull();
    }

    @Test
    void mesDaInstalacaoNoMeioDoMesFicaForaDaMedia() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2026, 11), HOJE, 30);

        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("1000"), LocalDate.of(2026, 11, 28)), meses);

        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(60);
        assertThat(r.mesesParaPagar()).isNull();
    }

    @Test
    void instalacaoNoDia1ContaOMesInteiroNaMedia() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2026, 11), HOJE, 300);
        meses.put(HOJE, 50.0);

        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("1000"), LocalDate.of(2026, 11, 1)), meses);

        assertThat(r.mesesParaPagar()).isEqualTo(3);
    }

    @Test
    void semDataOPrimeiroMesComGeracaoFicaForaDaMedia() {
        SortedMap<YearMonth, Double> meses = mesesDe(YearMonth.of(2026, 10), YearMonth.of(2026, 11), 300);
        meses.put(YearMonth.of(2026, 9), 50.0);
        meses.put(HOJE, 10.0);

        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("2000"), null), meses);

        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(660);
        assertThat(r.mesesParaPagar()).isEqualTo(5);
    }

    @Test
    void mesesCompletosSemGeracaoNaoPreveem() {
        RetornoSolar r = calcular(TARIFA, new Sistema(new BigDecimal("1000"), LocalDate.of(2026, 1, 1)),
                mesesDe(YearMonth.of(2026, 1), HOJE, 0));

        assertThat(r.devolvido()).isZero();
        assertThat(r.mesesParaPagar()).isNull();
    }

    @Test
    void oMesEscolhidoNaoMudaODesdeNemOTotal() {
        SortedMap<YearMonth, Double> historico = mesesDe(YearMonth.of(2026, 1), HOJE, 100);
        SortedMap<YearMonth, Double> comOEscolhido = new TreeMap<>(historico);
        comOEscolhido.putAll(mesesDe(YearMonth.of(2024, 1), YearMonth.of(2024, 12), 50));

        RetornoSolar r = RetornoDoSolar.calcular(HOJE, YearMonth.of(2024, 3), TARIFA, SEM_SISTEMA, historico, comOEscolhido);

        assertThat(r.desde()).isEqualTo(YearMonth.of(2026, 1));
        assertThat(r.kwhDesdeAInstalacao()).isEqualTo(1200);
        assertThat(r.kwhDoMes()).isEqualTo(50);
    }
}

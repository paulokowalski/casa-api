package com.kowalski.casaapi.conta;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContaLancamentoTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 23, 12, 0);
    private static final LocalDate DEZEMBRO = LocalDate.of(2026, 12, 1);
    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 12, 10);
    private static final BigDecimal CEM = new BigDecimal("100.00");

    private static ContaLancamento lancamento(boolean debitoAutomatico, boolean valorVariavel) {
        Conta conta = Conta.nova(new DadosDaConta("Luz", TipoConta.RECORRENTE, CEM, 10, LocalDate.of(2026, 1, 1),
                null, null, null, null, valorVariavel, debitoAutomatico), AGORA);
        return conta.lancamentoDe(DEZEMBRO, null);
    }

    @Test
    void lancamentoNasceComOVencimentoDoMesEEmAberto() {
        ContaLancamento l = lancamento(false, false);

        assertThat(l.getVencimento()).isEqualTo(VENCIMENTO);
        assertThat(l.getValor()).isEqualByComparingTo(CEM);
        assertThat(l.isPaga()).isFalse();
        assertThat(l.isBaixaManual()).isFalse();
        assertThat(l.getDataPagamento()).isNull();
    }

    @Test
    void marcarPagaSemDataUsaHoje() {
        ContaLancamento l = lancamento(false, false);

        l.marcarPaga(true, null, LocalDate.of(2026, 12, 5));

        assertThat(l.isPaga()).isTrue();
        assertThat(l.getDataPagamento()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(l.isBaixaManual()).isTrue();
    }

    @Test
    void marcarPagaComDataInformadaUsaAData() {
        ContaLancamento l = lancamento(false, false);

        l.marcarPaga(true, LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5));

        assertThat(l.getDataPagamento()).isEqualTo(LocalDate.of(2026, 12, 3));
    }

    @Test
    void desmarcarApagaADataDePagamento() {
        ContaLancamento l = lancamento(false, false);
        l.marcarPaga(true, null, VENCIMENTO);

        l.marcarPaga(false, LocalDate.of(2026, 12, 3), VENCIMENTO);

        assertThat(l.isPaga()).isFalse();
        assertThat(l.getDataPagamento()).isNull();
    }

    @Test
    void debitoAutomaticoBaixaNoVencimentoOuDepois() {
        ContaLancamento l = lancamento(true, false);

        assertThat(l.baixaAutomaticaPendenteEm(VENCIMENTO.minusDays(1))).isFalse();
        assertThat(l.baixaAutomaticaPendenteEm(VENCIMENTO)).isTrue();
        assertThat(l.baixaAutomaticaPendenteEm(VENCIMENTO.plusDays(20))).isTrue();
    }

    @Test
    void semDebitoAutomaticoNuncaBaixaSozinho() {
        assertThat(lancamento(false, false).baixaAutomaticaPendenteEm(VENCIMENTO.plusDays(1))).isFalse();
    }

    @Test
    void baixarNoVencimentoPagaComADataDoVencimento() {
        ContaLancamento l = lancamento(true, false);

        l.baixarNoVencimento();

        assertThat(l.isPaga()).isTrue();
        assertThat(l.getDataPagamento()).isEqualTo(VENCIMENTO);
        assertThat(l.baixaAutomaticaPendenteEm(VENCIMENTO.plusDays(1))).isFalse();
    }

    @Test
    void depoisDeDesmarcarODebitoAutomaticoNaoPagaDeNovo() {
        ContaLancamento l = lancamento(true, false);
        l.baixarNoVencimento();

        l.marcarPaga(false, null, VENCIMENTO.plusDays(1));

        assertThat(l.isPaga()).isFalse();
        assertThat(l.isBaixaManual()).isTrue();
        assertThat(l.baixaAutomaticaPendenteEm(VENCIMENTO.plusDays(30))).isFalse();
    }

    @Test
    void corrigirDataDePagamentoMudaSoQuandoEstaPaga() {
        ContaLancamento l = lancamento(false, false);
        l.marcarPaga(true, null, VENCIMENTO);

        l.corrigirDataDePagamento(LocalDate.of(2026, 12, 8));

        assertThat(l.getDataPagamento()).isEqualTo(LocalDate.of(2026, 12, 8));
    }

    @Test
    void corrigirDataDePagamentoDeLancamentoEmAbertoNaoFazNada() {
        ContaLancamento l = lancamento(false, false);

        l.corrigirDataDePagamento(LocalDate.of(2026, 12, 8));

        assertThat(l.getDataPagamento()).isNull();
        assertThat(l.isPaga()).isFalse();
    }

    @Test
    void valorRealSubstituiOEstimado() {
        ContaLancamento l = lancamento(false, true);
        assertThat(l.isValorEstimado()).isTrue();

        l.registrarValorReal(new BigDecimal("87.35"));

        assertThat(l.getValor()).isEqualByComparingTo("87.35");
        assertThat(l.isValorEstimado()).isFalse();
    }

    @Test
    void valorRealZeroOuNegativoEhRecusadoSemMudarNada() {
        ContaLancamento l = lancamento(false, true);

        assertThatThrownBy(() -> l.registrarValorReal(BigDecimal.ZERO)).hasMessage("O valor deve ser maior que zero");
        assertThatThrownBy(() -> l.registrarValorReal(new BigDecimal("-1.00"))).hasMessage("O valor deve ser maior que zero");
        assertThat(l.getValor()).isEqualByComparingTo(CEM);
        assertThat(l.isValorEstimado()).isTrue();
    }
}

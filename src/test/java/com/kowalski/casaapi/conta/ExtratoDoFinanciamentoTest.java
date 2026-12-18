package com.kowalski.casaapi.conta;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.conta.ExtratoDoFinanciamento.Parcela;
import com.kowalski.casaapi.conta.ExtratoDoFinanciamento.Situacao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class ExtratoDoFinanciamentoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 23);

    private static Conta financiamento(int parcelaInicial, int total, LocalDate inicio) {
        Conta c = new Conta();
        com(c, "id", UUID.randomUUID());
        com(c, "descricao", "CARRO");
        com(c, "tipo", TipoConta.PARCELADA);
        com(c, "valor", new BigDecimal("100.00"));
        com(c, "diaVencimento", 10);
        com(c, "competenciaInicio", inicio);
        com(c, "parcelaInicial", parcelaInicial);
        com(c, "totalParcelas", total);
        com(c, "competenciaFim", inicio.plusMonths((long) total - parcelaInicial));
        return c;
    }

    private static ContaLancamento lancamento(Conta conta, LocalDate competencia, boolean paga, LocalDate dataPagamento) {
        ContaLancamento l = conta.lancamentoDe(competencia, null);
        com(l, "paga", paga);
        com(l, "dataPagamento", dataPagamento);
        com(l, "baixaManual", true);
        return l;
    }

    @Test
    void parcelasDeAntesDoCadastroContamComoPagasNosMesesAnteriores() {
        Conta conta = financiamento(3, 6, LocalDate.of(2026, 10, 1));

        var extrato = ExtratoDoFinanciamento.de(conta, List.of(), HOJE);

        assertThat(extrato.parcelas()).extracting(Parcela::numero, Parcela::competencia, Parcela::situacao).containsExactly(
                tuple(1, "2026-08", Situacao.ANTES_DO_CADASTRO),
                tuple(2, "2026-09", Situacao.ANTES_DO_CADASTRO),
                tuple(3, "2026-10", Situacao.ATRASADA),
                tuple(4, "2026-11", Situacao.ATRASADA),
                tuple(5, "2026-12", Situacao.A_VENCER),
                tuple(6, "2027-01", Situacao.A_VENCER));
        assertThat(extrato.primeiroMes()).isEqualTo("2026-08");
        assertThat(extrato.ultimoMes()).isEqualTo("2027-01");
    }

    @Test
    void lancamentoGravadoDaOValorEADataDoPagamento() {
        Conta conta = financiamento(1, 3, LocalDate.of(2026, 10, 1));
        ContaLancamento outubro = lancamento(conta, LocalDate.of(2026, 10, 1), true, LocalDate.of(2026, 10, 8));
        com(outubro, "valor", new BigDecimal("98.50"));

        var extrato = ExtratoDoFinanciamento.de(conta, List.of(outubro), HOJE);

        Parcela primeira = extrato.parcelas().getFirst();
        assertThat(primeira.situacao()).isEqualTo(Situacao.PAGA);
        assertThat(primeira.valor()).isEqualByComparingTo("98.50");
        assertThat(primeira.dataPagamento()).isEqualTo(LocalDate.of(2026, 10, 8));
    }

    @Test
    void ultimasParcelasAntecipadasAparecemNosMesesOriginais() {
        Conta conta = financiamento(1, 6, LocalDate.of(2026, 10, 1));
        conta.anteciparUltimas(2, LocalDate.of(2026, 11, 1));

        var extrato = ExtratoDoFinanciamento.de(conta, List.of(), HOJE);

        assertThat(extrato.parcelas().subList(4, 6)).extracting(Parcela::competencia, Parcela::situacao).containsExactly(
                tuple("2027-02", Situacao.ANTECIPADA),
                tuple("2027-03", Situacao.ANTECIPADA));
        assertThat(extrato.ultimoMes()).isEqualTo("2027-01");
        assertThat(extrato.ultimoMesOriginal()).isEqualTo("2027-03");
        assertThat(extrato.resumo().antecipadas()).isEqualTo(2);
        assertThat(extrato.resumo().valorAntecipado()).isEqualByComparingTo("200.00");
    }

    @Test
    void debitoAutomaticoVencidoContaComoPagoNoVencimento() {
        Conta conta = financiamento(1, 3, LocalDate.of(2026, 10, 1));
        com(conta, "debitoAutomatico", true);

        var extrato = ExtratoDoFinanciamento.de(conta, List.of(), HOJE);

        assertThat(extrato.parcelas()).extracting(Parcela::situacao)
                .containsExactly(Situacao.PAGA, Situacao.PAGA, Situacao.A_VENCER);
        assertThat(extrato.parcelas().getFirst().dataPagamento()).isEqualTo(LocalDate.of(2026, 10, 10));
    }

    @Test
    void resumoSomaCadaSituacao() {
        Conta conta = financiamento(2, 5, LocalDate.of(2026, 10, 1));
        ContaLancamento outubro = lancamento(conta, LocalDate.of(2026, 10, 1), true, LocalDate.of(2026, 10, 10));

        var resumo = ExtratoDoFinanciamento.de(conta, List.of(outubro), HOJE).resumo();

        assertThat(resumo.valorTotal()).isEqualByComparingTo("500.00");
        assertThat(resumo.pagas()).isEqualTo(2);
        assertThat(resumo.valorPago()).isEqualByComparingTo("200.00");
        assertThat(resumo.atrasadas()).isEqualTo(1);
        assertThat(resumo.valorAtrasado()).isEqualByComparingTo("100.00");
        assertThat(resumo.aVencer()).isEqualTo(2);
        assertThat(resumo.valorAVencer()).isEqualByComparingTo("200.00");
    }

    @Test
    void parcelasDepoisDoEncerramentoNaoSaoCobradas() {
        Conta conta = financiamento(1, 6, LocalDate.of(2026, 10, 1));
        conta.anteciparUltimas(1, LocalDate.of(2026, 11, 1));
        conta.encerrarAntesDe(LocalDate.of(2027, 1, 1));

        var extrato = ExtratoDoFinanciamento.de(conta, List.of(), HOJE);

        assertThat(extrato.parcelas()).extracting(Parcela::situacao).containsExactly(
                Situacao.ATRASADA, Situacao.ATRASADA, Situacao.A_VENCER,
                Situacao.ENCERRADA, Situacao.ENCERRADA, Situacao.ANTECIPADA);
        assertThat(extrato.ultimoMes()).isEqualTo("2026-12");
        assertThat(extrato.resumo().aVencer()).isEqualTo(1);
        assertThat(extrato.resumo().encerradas()).isEqualTo(2);
        assertThat(extrato.resumo().valorEncerrado()).isEqualByComparingTo("200.00");
    }

    @Test
    void contaQueNaoEParceladaNaoTemExtrato() {
        Conta conta = financiamento(1, 3, LocalDate.of(2026, 10, 1));
        com(conta, "tipo", TipoConta.RECORRENTE);

        assertThatThrownBy(() -> ExtratoDoFinanciamento.de(conta, List.of(), HOJE))
                .isInstanceOf(RegraDeNegocioException.class);
    }
}

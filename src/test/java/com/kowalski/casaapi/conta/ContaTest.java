package com.kowalski.casaapi.conta;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContaTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 23, 12, 0);
    private static final BigDecimal CEM = new BigDecimal("100.00");

    private static DadosDaConta dados(TipoConta tipo, LocalDate inicio, LocalDate fim, Integer parcelaInicial, Integer total) {
        return new DadosDaConta(" Internet ", tipo, CEM, 10, inicio, fim, parcelaInicial, total, null, false, false);
    }

    @Test
    void parceladaAceitaAte600ParcelasERecusaMais() {
        assertThat(Conta.nova(dados(TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), null, 1, 600), AGORA).getCompetenciaFim())
                .isEqualTo(LocalDate.of(2075, 12, 1));
        assertThatThrownBy(() -> Conta.nova(dados(TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), null, 1, 601), AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O total de parcelas deve ser no máximo 600");
    }

    @Test
    void parceladaTerminaPelasParcelasQueFaltam() {
        Conta conta = Conta.nova(dados(TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), null, 24, 48), AGORA);

        assertThat(conta.getDescricao()).isEqualTo("Internet");
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2028, 1, 1));
        assertThat(conta.parcelaNoMes(LocalDate.of(2026, 3, 1))).isEqualTo(26);
        assertThat(conta.getDataCadastro()).isEqualTo(AGORA);
    }

    @Test
    void unicaDuraUmMesERecorrentePodeNaoTerFim() {
        assertThat(Conta.nova(dados(TipoConta.UNICA, LocalDate.of(2026, 5, 1), null, null, null), AGORA).getCompetenciaFim())
                .isEqualTo(LocalDate.of(2026, 5, 1));
        Conta recorrente = Conta.nova(dados(TipoConta.RECORRENTE, LocalDate.of(2026, 5, 1), null, null, null), AGORA);
        assertThat(recorrente.getCompetenciaFim()).isNull();
        assertThat(recorrente.ativaEm(LocalDate.of(2099, 1, 1))).isTrue();
    }

    @Test
    void regrasDosCampos() {
        assertThatThrownBy(() -> Conta.nova(new DadosDaConta(" ", TipoConta.UNICA, CEM, 10, LocalDate.of(2026, 1, 1),
                null, null, null, null, false, false), AGORA)).hasMessage("A descrição é obrigatória");
        assertThatThrownBy(() -> Conta.nova(new DadosDaConta("x".repeat(121), TipoConta.UNICA, CEM, 10,
                LocalDate.of(2026, 1, 1), null, null, null, null, false, false), AGORA))
                .hasMessage("A descrição deve ter até 120 caracteres");
        assertThatThrownBy(() -> Conta.nova(new DadosDaConta("Luz", TipoConta.UNICA, BigDecimal.ZERO, 10,
                LocalDate.of(2026, 1, 1), null, null, null, null, false, false), AGORA))
                .hasMessage("O valor deve ser maior que zero");
        assertThatThrownBy(() -> Conta.nova(new DadosDaConta("Luz", TipoConta.UNICA, CEM, 32,
                LocalDate.of(2026, 1, 1), null, null, null, null, false, false), AGORA))
                .hasMessage("O dia do vencimento deve estar entre 1 e 31");
        assertThatThrownBy(() -> Conta.nova(dados(TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), null, 5, 4), AGORA))
                .hasMessage("A parcela atual deve estar entre 1 e o total de parcelas");
        assertThatThrownBy(() -> Conta.nova(dados(TipoConta.RECORRENTE, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 1), null, null), AGORA))
                .hasMessage("O último mês deve ser depois do primeiro");
    }

    @Test
    void contaInvalidaNaoMudaNada() {
        Conta conta = Conta.nova(dados(TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null, null, null), AGORA);

        assertThatThrownBy(() -> conta.alterar(new DadosDaConta("Outra", TipoConta.RECORRENTE, BigDecimal.ONE.negate(), 10,
                LocalDate.of(2027, 1, 1), null, null, null, null, true, true)));

        assertThat(conta.getDescricao()).isEqualTo("Internet");
        assertThat(conta.getCompetenciaInicio()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(conta.isValorVariavel()).isFalse();
    }

    @Test
    void situacaoDasParcelasAntesDuranteEDepois() {
        Conta conta = Conta.nova(dados(TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), null, 1, 12), AGORA);

        assertThat(conta.situacaoEm(LocalDate.of(2025, 12, 1)))
                .isEqualTo(new SituacaoDasParcelas(null, 12, new BigDecimal("1200.00")));
        assertThat(conta.situacaoEm(LocalDate.of(2026, 4, 1)))
                .isEqualTo(new SituacaoDasParcelas(4, 8, new BigDecimal("800.00")));
        assertThat(conta.situacaoEm(LocalDate.of(2027, 1, 1)))
                .isEqualTo(new SituacaoDasParcelas(null, 0, new BigDecimal("0.00")));
        assertThat(Conta.nova(dados(TipoConta.UNICA, LocalDate.of(2026, 1, 1), null, null, null), AGORA).situacaoEm(LocalDate.of(2026, 1, 1)))
                .isEqualTo(SituacaoDasParcelas.NAO_PARCELADA);
    }

    @Test
    void encerrarSoAdiantaOFim() {
        Conta semFim = Conta.nova(dados(TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null, null, null), AGORA);
        semFim.encerrarAntesDe(LocalDate.of(2026, 6, 1));
        assertThat(semFim.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 5, 1));

        Conta terminaAntes = Conta.nova(dados(TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 1), null, null), AGORA);
        terminaAntes.encerrarAntesDe(LocalDate.of(2026, 6, 1));
        assertThat(terminaAntes.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 3, 1));
    }

    @Test
    void lancamentoDeContaVariavelUsaOUltimoValorReal() {
        Conta luz = Conta.nova(new DadosDaConta("Luz", TipoConta.RECORRENTE, CEM, 31, LocalDate.of(2026, 1, 1),
                null, null, null, null, true, false), AGORA);

        ContaLancamento fevereiro = luz.lancamentoDe(LocalDate.of(2026, 2, 1), new BigDecimal("88.00"));
        ContaLancamento semHistorico = luz.lancamentoDe(LocalDate.of(2026, 2, 1), null);

        assertThat(fevereiro.getVencimento()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(fevereiro.getValor()).isEqualByComparingTo("88.00");
        assertThat(fevereiro.isValorEstimado()).isTrue();
        assertThat(semHistorico.getValor()).isEqualByComparingTo("100.00");
    }

    private static Conta financiamentoDe12(LocalDate inicio) {
        return Conta.nova(dados(TipoConta.PARCELADA, inicio, null, 1, 12), AGORA);
    }

    @Test
    void anteciparAsUltimasParcelasFazAContaTerminarAntes() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        LocalDate junho = LocalDate.of(2026, 6, 1);
        assertThat(conta.parcelasAntecipaveisEm(junho)).isEqualTo(6);

        conta.anteciparUltimas(5, junho);

        assertThat(conta.getParcelasAntecipadas()).isEqualTo(5);
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(conta.situacaoEm(junho)).isEqualTo(new SituacaoDasParcelas(6, 1, CEM));
        assertThat(conta.ultimaParcelaEm(LocalDate.of(2026, 7, 1))).isTrue();
        assertThat(conta.parcelasAntecipaveisEm(junho)).isEqualTo(1);
    }

    @Test
    void desfazerAAntecipacaoVoltaAsParcelasParaOsMesesDelas() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.anteciparUltimas(5, LocalDate.of(2026, 6, 1));

        conta.desfazerAntecipacao();

        assertThat(conta.getParcelasAntecipadas()).isZero();
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThatThrownBy(conta::desfazerAntecipacao).hasMessage("Esta conta não tem parcelas antecipadas");
    }

    @Test
    void desfazerAAntecipacaoDeContaEncerradaDepoisNaoPassaDoEncerramento() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.anteciparUltimas(3, LocalDate.of(2026, 6, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        conta.desfazerAntecipacao();

        assertThat(conta.getParcelasAntecipadas()).isZero();
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 7, 1));
    }

    private static DadosDaConta financiamento(String descricao, LocalDate inicio, int total) {
        return new DadosDaConta(descricao, TipoConta.PARCELADA, CEM, 10, inicio, null, 1, total, null, false, false);
    }

    @Test
    void editarContaParceladaEncerradaMantemOEncerramento() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        conta.alterar(financiamento("Financiamento do carro", LocalDate.of(2026, 1, 1), 12));

        assertThat(conta.getDescricao()).isEqualTo("Financiamento do carro");
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(conta.ativaEm(LocalDate.of(2026, 8, 1))).isFalse();
        assertThat(conta.ultimaParcelaCobrada()).isEqualTo(7);
    }

    @Test
    void aumentarAsParcelasDeContaEncerradaNaoReabre() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        conta.alterar(financiamento("Internet", LocalDate.of(2026, 1, 1), 24));

        assertThat(conta.getTotalParcelas()).isEqualTo(24);
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 7, 1));
    }

    @Test
    void diminuirAsParcelasAntesDoEncerramentoUsaONovoFim() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        conta.alterar(financiamento("Internet", LocalDate.of(2026, 1, 1), 5));

        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 5, 1));
    }

    @Test
    void contaEncerradaNaoComecaDepoisDoEncerramento() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        assertThatThrownBy(() -> conta.alterar(financiamento("Internet", LocalDate.of(2026, 9, 1), 12)))
                .hasMessage("Esta conta foi encerrada em 07/2026: o primeiro mês não pode ser depois disso");
        assertThat(conta.getCompetenciaInicio()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 7, 1));
    }

    @Test
    void editarContaParceladaNaoEncerradaRecalculaOFim() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));

        conta.alterar(financiamento("Internet", LocalDate.of(2026, 1, 1), 24));

        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2027, 12, 1));
    }

    @Test
    void editarContaEncerradaComAntecipacaoMantemOEncerramento() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.anteciparUltimas(3, LocalDate.of(2026, 6, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        conta.alterar(financiamento("Internet", LocalDate.of(2026, 1, 1), 12));

        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(conta.getParcelasAntecipadas()).isEqualTo(3);
    }

    @Test
    void contaEncerradaNaoContaAsParcelasQueNaoSeraoCobradas() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        assertThat(conta.situacaoEm(LocalDate.of(2026, 4, 1))).isEqualTo(new SituacaoDasParcelas(4, 3, new BigDecimal("300.00")));
        assertThat(conta.situacaoEm(LocalDate.of(2026, 7, 1))).isEqualTo(new SituacaoDasParcelas(7, 0, new BigDecimal("0.00")));
        assertThat(conta.situacaoEm(LocalDate.of(2025, 12, 1))).isEqualTo(new SituacaoDasParcelas(null, 7, new BigDecimal("700.00")));
        assertThat(conta.situacaoEm(LocalDate.of(2026, 8, 1))).isEqualTo(new SituacaoDasParcelas(null, 0, new BigDecimal("0.00")));
    }

    @Test
    void contaEncerradaComAntecipacaoContaAteOEncerramento() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.anteciparUltimas(3, LocalDate.of(2026, 6, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 8, 1));

        assertThat(conta.situacaoEm(LocalDate.of(2026, 6, 1))).isEqualTo(new SituacaoDasParcelas(6, 1, CEM));
    }

    @Test
    void naoAntecipaContaEncerradaAntesDoFim() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.encerrarAntesDe(LocalDate.of(2026, 9, 1));

        assertThat(conta.parcelasAntecipaveisEm(LocalDate.of(2026, 6, 1))).isZero();
        assertThatThrownBy(() -> conta.anteciparUltimas(1, LocalDate.of(2026, 6, 1)))
                .hasMessage("Não há parcelas futuras para antecipar");
    }

    @Test
    void naoAntecipaAParcelaDoMesNemMaisDoQueFalta() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));

        assertThatThrownBy(() -> conta.anteciparUltimas(7, LocalDate.of(2026, 6, 1)))
                .hasMessage("Dá para antecipar de 1 a 6 parcelas");
        assertThatThrownBy(() -> conta.anteciparUltimas(1, LocalDate.of(2026, 12, 1)))
                .hasMessage("Não há parcelas futuras para antecipar");
        assertThatThrownBy(() -> Conta.nova(dados(TipoConta.RECORRENTE, LocalDate.of(2026, 1, 1), null, null, null), AGORA)
                .anteciparUltimas(1, LocalDate.of(2026, 6, 1)))
                .hasMessage("Só dá para antecipar parcelas de uma conta parcelada");
    }

    @Test
    void contaQueAindaNaoComecouGuardaAoMenosUmaParcela() {
        Conta conta = financiamentoDe12(LocalDate.of(2027, 1, 1));

        assertThat(conta.parcelasAntecipaveisEm(LocalDate.of(2026, 6, 1))).isEqualTo(11);
    }

    @Test
    void editarAContaMantemAAntecipacao() {
        Conta conta = financiamentoDe12(LocalDate.of(2026, 1, 1));
        conta.anteciparUltimas(5, LocalDate.of(2026, 6, 1));

        conta.alterar(dados(TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), null, 1, 12));
        assertThat(conta.getCompetenciaFim()).isEqualTo(LocalDate.of(2026, 7, 1));

        assertThatThrownBy(() -> conta.alterar(dados(TipoConta.PARCELADA, LocalDate.of(2026, 1, 1), null, 1, 5)))
                .hasMessage("Esta conta tem 5 parcelas antecipadas: desfaça a antecipação antes de diminuir as parcelas");
    }
}

package com.kowalski.casaapi.conta;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EntradasDaContaTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<String> mensagens(Object dados) {
        return VALIDADOR.validate(dados).stream().map(ConstraintViolation::getMessage).toList();
    }

    private static ContaInput conta(Long pessoaId, String descricao, TipoConta tipo, BigDecimal valor, Integer dia,
                                    String inicio, BigDecimal juros) {
        return new ContaInput(pessoaId, null, descricao, tipo, valor, dia, inicio, null, null, null, juros, false, false);
    }

    private static ContaInput contaValida() {
        return conta(1L, "Internet", TipoConta.RECORRENTE, new BigDecimal("129.90"), 10, "2026-01", null);
    }

    @Test
    void contaValidaPassa() {
        assertThat(mensagens(contaValida())).isEmpty();
    }

    @Test
    void semPessoaPedeAPessoa() {
        assertThat(mensagens(conta(null, "Internet", TipoConta.RECORRENTE, BigDecimal.TEN, 10, "2026-01", null)))
                .containsExactly("A pessoa é obrigatória");
    }

    @Test
    void descricaoAusenteOuEmBrancoEObrigatoria() {
        assertThat(mensagens(conta(1L, null, TipoConta.RECORRENTE, BigDecimal.TEN, 10, "2026-01", null)))
                .containsExactly("A descrição é obrigatória");
        assertThat(mensagens(conta(1L, "   ", TipoConta.RECORRENTE, BigDecimal.TEN, 10, "2026-01", null)))
                .containsExactly("A descrição é obrigatória");
    }

    @Test
    void descricaoCom120CaracteresPassaECom121ERecusada() {
        assertThat(mensagens(conta(1L, "A".repeat(120), TipoConta.RECORRENTE, BigDecimal.TEN, 10, "2026-01", null))).isEmpty();
        assertThat(mensagens(conta(1L, "A".repeat(121), TipoConta.RECORRENTE, BigDecimal.TEN, 10, "2026-01", null)))
                .containsExactly("A descrição deve ter até 120 caracteres");
    }

    @Test
    void espacosEmVoltaDaDescricaoSaemENaoContamNoLimite() {
        ContaInput input = conta(1L, "  " + "A".repeat(120) + "  ", TipoConta.RECORRENTE, BigDecimal.TEN, 10, "2026-01", null);
        assertThat(input.descricao()).isEqualTo("A".repeat(120));
        assertThat(mensagens(input)).isEmpty();
    }

    @Test
    void semTipoPedeOTipo() {
        assertThat(mensagens(conta(1L, "Internet", null, BigDecimal.TEN, 10, "2026-01", null)))
                .containsExactly("O tipo é obrigatório (RECORRENTE, PARCELADA ou UNICA)");
    }

    @Test
    void valorAusenteZeroOuNegativoERecusado() {
        for (BigDecimal valor : new BigDecimal[]{null, BigDecimal.ZERO, new BigDecimal("-0.01")}) {
            assertThat(mensagens(conta(1L, "Internet", TipoConta.RECORRENTE, valor, 10, "2026-01", null)))
                    .containsExactly("O valor deve ser maior que zero");
        }
        assertThat(mensagens(conta(1L, "Internet", TipoConta.RECORRENTE, new BigDecimal("0.01"), 10, "2026-01", null))).isEmpty();
    }

    @Test
    void diaDoVencimentoVaiDe1A31EEObrigatorio() {
        assertThat(mensagens(conta(1L, "Internet", TipoConta.RECORRENTE, BigDecimal.TEN, 1, "2026-01", null))).isEmpty();
        assertThat(mensagens(conta(1L, "Internet", TipoConta.RECORRENTE, BigDecimal.TEN, 31, "2026-01", null))).isEmpty();
        for (Integer dia : new Integer[]{null, 0, 32}) {
            assertThat(mensagens(conta(1L, "Internet", TipoConta.RECORRENTE, BigDecimal.TEN, dia, "2026-01", null)))
                    .containsExactly("O dia do vencimento deve estar entre 1 e 31");
        }
    }

    @Test
    void primeiroMesEObrigatorio() {
        for (String inicio : new String[]{null, " "}) {
            assertThat(mensagens(conta(1L, "Internet", TipoConta.RECORRENTE, BigDecimal.TEN, 10, inicio, null)))
                    .containsExactly("O campo competenciaInicio é obrigatório (formato aaaa-mm)");
        }
    }

    @Test
    void jurosZeroOuVaziosPassamENegativosSaoRecusados() {
        assertThat(mensagens(conta(1L, "Internet", TipoConta.PARCELADA, BigDecimal.TEN, 10, "2026-01", BigDecimal.ZERO))).isEmpty();
        assertThat(mensagens(conta(1L, "Internet", TipoConta.PARCELADA, BigDecimal.TEN, 10, "2026-01", new BigDecimal("-0.01"))))
                .containsExactly("Os juros não podem ser negativos");
    }

    @Test
    void antecipacaoPedeAQuantidadeDeParcelas() {
        assertThat(mensagens(new AntecipacaoInput(5, null, null))).isEmpty();
        assertThat(mensagens(new AntecipacaoInput(null, null, null))).containsExactly("Informe quantas parcelas foram antecipadas");
    }

    @Test
    void valorPagoNaAntecipacaoEOpcionalMasPrecisaSerPositivo() {
        assertThat(mensagens(new AntecipacaoInput(5, new BigDecimal("2350.00"), LocalDate.of(2026, 12, 1)))).isEmpty();
        assertThat(mensagens(new AntecipacaoInput(5, BigDecimal.ZERO, null))).containsExactly("O valor deve ser maior que zero");
    }

    @Test
    void lancamentoSemNadaPassaEValorPrecisaSerPositivo() {
        assertThat(mensagens(new LancamentoInput(null, null, null))).isEmpty();
        assertThat(mensagens(new LancamentoInput(true, new BigDecimal("0.01"), null))).isEmpty();
        assertThat(mensagens(new LancamentoInput(null, BigDecimal.ZERO, null))).containsExactly("O valor deve ser maior que zero");
        assertThat(mensagens(new LancamentoInput(null, new BigDecimal("-5"), null))).containsExactly("O valor deve ser maior que zero");
    }
}

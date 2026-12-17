package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CartaoDtosTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<String> mensagens(Object dados) {
        return VALIDADOR.validate(dados).stream().map(ConstraintViolation::getMessage).toList();
    }

    @Test
    void cartaoValidoPassa() {
        assertThat(mensagens(new CartaoInput("NUBANK", 10))).isEmpty();
    }

    @Test
    void nomeAusenteOuEmBrancoPedeONome() {
        assertThat(mensagens(new CartaoInput(null, 5))).containsExactly("Informe o nome do cartão");
        assertThat(mensagens(new CartaoInput("   ", 5))).containsExactly("Informe o nome do cartão");
    }

    @Test
    void nomeCom60CaracteresPassaECom61ERecusado() {
        assertThat(mensagens(new CartaoInput("A".repeat(60), 5))).isEmpty();
        assertThat(mensagens(new CartaoInput("A".repeat(61), 5))).containsExactly("O nome pode ter até 60 caracteres");
    }

    @Test
    void espacosEmVoltaSaemDoNomeENaoContamNoLimite() {
        var dados = new CartaoInput("  " + "A".repeat(60) + "  ", 5);

        assertThat(dados.nome()).isEqualTo("A".repeat(60));
        assertThat(mensagens(dados)).isEmpty();
    }

    @Test
    void diaDeVencimentoDe1A31PassaEVazioTambem() {
        assertThat(mensagens(new CartaoInput("C6", 1))).isEmpty();
        assertThat(mensagens(new CartaoInput("C6", 31))).isEmpty();
        assertThat(mensagens(new CartaoInput("C6", null))).isEmpty();
    }

    @Test
    void diaDeVencimentoForaDe1A31ERecusado() {
        assertThat(mensagens(new CartaoInput("C6", 0))).containsExactly("O dia de vencimento vai de 1 a 31");
        assertThat(mensagens(new CartaoInput("C6", 32))).containsExactly("O dia de vencimento vai de 1 a 31");
    }

    @Test
    void faturaSemDizerSeEstaPagaERecusada() {
        assertThat(mensagens(new SituacaoDaFaturaInput(null, LocalDate.of(2026, 12, 10)))).containsExactly("Informe se a fatura está paga");
    }

    @Test
    void faturaPagaSemDataPassa() {
        assertThat(mensagens(new SituacaoDaFaturaInput(true, null))).isEmpty();
    }
}

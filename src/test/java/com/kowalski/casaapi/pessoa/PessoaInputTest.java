package com.kowalski.casaapi.pessoa;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PessoaInputTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<String> mensagens(PessoaInput dados) {
        return VALIDADOR.validate(dados).stream().map(ConstraintViolation::getMessage).toList();
    }

    private static PessoaInput pessoa(String nome, String email, String senha) {
        return new PessoaInput(nome, email, senha, null, null, null, null);
    }

    @Test
    void pessoaComNomeEEmailPassa() {
        assertThat(mensagens(pessoa("Ana", "ana@x.com", null))).isEmpty();
    }

    @Test
    void nomeAusenteOuEmBrancoEObrigatorio() {
        assertThat(mensagens(pessoa(null, "ana@x.com", null))).containsExactly("O nome é obrigatório");
        assertThat(mensagens(pessoa("  ", "ana@x.com", null))).containsExactly("O nome é obrigatório");
    }

    @Test
    void emailAusenteOuEmBrancoEObrigatorio() {
        assertThat(mensagens(pessoa("Ana", null, null))).containsExactly("O e-mail é obrigatório");
        assertThat(mensagens(pessoa("Ana", "  ", null))).containsExactly("O e-mail é obrigatório");
    }

    @Test
    void senhaVaziaContinuaPermitidaParaManterAAtual() {
        assertThat(mensagens(pessoa("Ana", "ana@x.com", ""))).isEmpty();
    }
}

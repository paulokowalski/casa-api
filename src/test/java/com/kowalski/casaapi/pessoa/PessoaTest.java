package com.kowalski.casaapi.pessoa;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PessoaTest {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void senhaCurtaNaoPode() {
        Pessoa pessoa = new Pessoa();

        assertThatThrownBy(() -> pessoa.definirSenha("1234567", encoder))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A senha precisa ter pelo menos 8 caracteres.");
        assertThat(pessoa.isTemAcesso()).isFalse();
    }

    @Test
    void senhaGuardaSoOHash() {
        Pessoa pessoa = new Pessoa();

        pessoa.definirSenha("12345678", encoder);

        assertThat(pessoa.getSenhaHash()).isNotEqualTo("12345678");
        assertThat(encoder.matches("12345678", pessoa.getSenhaHash())).isTrue();
        assertThat(pessoa.isTemAcesso()).isTrue();
    }

    @Test
    void dadosSemEspacosNasPontas() {
        Pessoa pessoa = new Pessoa();

        pessoa.alterarDados(" Ana ", " ana@x.com ");

        assertThat(pessoa.getNome()).isEqualTo("Ana");
        assertThat(pessoa.getEmail()).isEqualTo("ana@x.com");
    }

    @Test
    void nomeEEmailSaoObrigatorios() {
        Pessoa pessoa = new Pessoa();

        assertThatThrownBy(() -> pessoa.alterarDados(" ", "a@x.com")).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> pessoa.alterarDados("Ana", null)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void tarifaArredondaParaQuatroCasas() {
        Pessoa pessoa = new Pessoa();

        pessoa.definirTarifaEnergia(new BigDecimal("0.954449"));

        assertThat(pessoa.getTarifaEnergia()).isEqualByComparingTo("0.9544").hasScaleOf(4);
    }

    @Test
    void tarifaVaziaOuZeroApaga() {
        Pessoa pessoa = new Pessoa();
        pessoa.definirTarifaEnergia(new BigDecimal("0.95"));

        pessoa.definirTarifaEnergia(BigDecimal.ZERO);
        assertThat(pessoa.getTarifaEnergia()).isNull();

        pessoa.definirTarifaEnergia(new BigDecimal("0.95"));
        pessoa.definirTarifaEnergia(null);
        assertThat(pessoa.getTarifaEnergia()).isNull();
    }

    @Test
    void tarifaLogoAbaixoDoLimitePode() {
        Pessoa pessoa = new Pessoa();

        pessoa.definirTarifaEnergia(new BigDecimal("99.99994"));

        assertThat(pessoa.getTarifaEnergia()).isEqualByComparingTo("99.9999");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.5", "100", "99.99995", "0.00004"})
    void tarifaNegativaForaDoLimiteOuQueArredondaParaZeroNaoPode(String valor) {
        Pessoa pessoa = new Pessoa();
        pessoa.definirTarifaEnergia(new BigDecimal("0.95"));

        assertThatThrownBy(() -> pessoa.definirTarifaEnergia(new BigDecimal(valor)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A tarifa é o valor de 1 kWh em reais (ex.: 0,95)");
        assertThat(pessoa.getTarifaEnergia()).isEqualByComparingTo("0.95");
    }

    @Test
    void senhaAceitaAte72BytesEAcentoContaPorDois() {
        PasswordEncoder encoder = new BCryptPasswordEncoder(4);
        Pessoa pessoa = new Pessoa();

        pessoa.definirSenha("a".repeat(72), encoder);
        assertThat(pessoa.getVersaoSessao()).isEqualTo(1);
        for (String longa : List.of("a".repeat(73), "\u00e1".repeat(37))) {
            assertThatThrownBy(() -> pessoa.definirSenha(longa, encoder)).isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A senha pode ter até 72 caracteres (acento conta por dois).");
        }
        assertThat(pessoa.getVersaoSessao()).isEqualTo(1);
    }
}

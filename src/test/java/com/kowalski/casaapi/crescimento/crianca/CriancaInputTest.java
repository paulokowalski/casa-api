package com.kowalski.casaapi.crescimento.crianca;

import com.kowalski.casaapi.crescimento.crianca.CriancaDtos.CriancaInput;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;

import static com.kowalski.casaapi.crescimento.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.crescimento.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class CriancaInputTest {

    private static CriancaInput crianca(String nome, LocalDate nascimento, Sexo sexo) {
        return new CriancaInput(nome, nascimento, sexo, null, null, null, null, null);
    }

    private static CriancaInput aoNascer(Double semanas, Double pesoKg, Double comprimentoCm, Double perimetroCm) {
        return new CriancaInput("Ana", HOJE, Sexo.F, semanas, pesoKg, comprimentoCm, perimetroCm, null);
    }

    @Test
    void criancaCompletaPassa() {
        assertThat(mensagens(new CriancaInput("Ana", HOJE.minusMonths(3), Sexo.F, 39.0, 3.25, 49.5, 34.5, null))).isEmpty();
    }

    @Test
    void nomeEObrigatorioEVaiAte60CaracteresSemOsEspacosEmVolta() {
        for (String nome : Arrays.asList(null, "", "   ")) {
            assertThat(mensagens(crianca(nome, HOJE, Sexo.F))).as(String.valueOf(nome)).containsExactly("Informe o nome da criança");
        }
        assertThat(mensagens(crianca("  " + "A".repeat(60) + " ", HOJE, Sexo.F))).isEmpty();
        assertThat(crianca("  Ana ", HOJE, Sexo.F).nome()).isEqualTo("Ana");
        assertThat(mensagens(crianca("A".repeat(61), HOJE, Sexo.F))).containsExactly("O nome pode ter até 60 caracteres");
    }

    @Test
    void nascimentoEObrigatorioEPodeSerHojeMasNaoAmanha() {
        assertThat(mensagens(crianca("Ana", null, Sexo.F))).containsExactly("Informe a data de nascimento");
        assertThat(mensagens(crianca("Ana", HOJE, Sexo.F))).isEmpty();
        assertThat(mensagens(crianca("Ana", HOJE.plusDays(1), Sexo.F))).containsExactly("A data de nascimento não pode ser no futuro");
    }

    @Test
    void sexoEObrigatorio() {
        assertThat(mensagens(crianca("Ana", HOJE, null)))
                .containsExactly("Informe o sexo (as curvas da OMS são diferentes para meninos e meninas)");
    }

    @Test
    void medidasAoNascerSaoOpcionaisEAceitamOsLimites() {
        assertThat(mensagens(aoNascer(null, null, null, null))).isEmpty();
        assertThat(mensagens(aoNascer(22.0, 0.3, 20.0, 18.0))).isEmpty();
        assertThat(mensagens(aoNascer(44.0, 7.0, 65.0, 45.0))).isEmpty();
    }

    @Test
    void medidasAoNascerForaDaFaixaSaoRecusadas() {
        assertThat(mensagens(aoNascer(21.9, null, null, null))).containsExactly("A idade gestacional deve estar entre 22 e 44 semanas");
        assertThat(mensagens(aoNascer(44.1, null, null, null))).containsExactly("A idade gestacional deve estar entre 22 e 44 semanas");
        assertThat(mensagens(aoNascer(Double.NaN, null, null, null))).isNotEmpty().containsOnly("A idade gestacional deve estar entre 22 e 44 semanas");
        assertThat(mensagens(aoNascer(null, 0.29, null, null))).containsExactly("O peso ao nascer deve estar em kg, por exemplo 3,25");
        assertThat(mensagens(aoNascer(null, 3250.0, null, null))).containsExactly("O peso ao nascer deve estar em kg, por exemplo 3,25");
        assertThat(mensagens(aoNascer(null, null, 19.9, null))).containsExactly("O comprimento ao nascer deve estar em cm, por exemplo 49,5");
        assertThat(mensagens(aoNascer(null, null, 65.1, null))).containsExactly("O comprimento ao nascer deve estar em cm, por exemplo 49,5");
        assertThat(mensagens(aoNascer(null, null, null, 17.9))).containsExactly("O perímetro cefálico ao nascer deve estar em cm, por exemplo 34,5");
        assertThat(mensagens(aoNascer(null, null, null, 45.1))).containsExactly("O perímetro cefálico ao nascer deve estar em cm, por exemplo 34,5");
    }
}

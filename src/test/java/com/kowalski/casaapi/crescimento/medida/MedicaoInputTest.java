package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.crescimento.medida.MedidaDtos.MedicaoInput;
import org.junit.jupiter.api.Test;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class MedicaoInputTest {

    static MedicaoInput medidas(Double peso, Double comprimento, Double perimetro) {
        return new MedicaoInput(HOJE, peso, comprimento, perimetro, null);
    }

    @Test
    void medicaoDeHojeNosLimitesPassa() {
        assertThat(mensagens(medidas(0.3, 20.0, 18.0))).isEmpty();
        assertThat(mensagens(medidas(80.0, 200.0, 65.0))).isEmpty();
        assertThat(mensagens(medidas(null, null, null))).isEmpty();
    }

    @Test
    void dataEObrigatoriaENaoPodeSerNoFuturo() {
        assertThat(mensagens(new MedicaoInput(null, 7.0, null, null, null))).containsExactly("Informe a data");
        assertThat(mensagens(new MedicaoInput(HOJE.plusDays(1), 7.0, null, null, null)))
                .containsExactly("A data não pode ser no futuro");
    }

    @Test
    void pesoForaDaFaixaERecusado() {
        assertThat(mensagens(medidas(0.29, null, null))).containsExactly("O peso deve estar em kg, por exemplo 7,35");
        assertThat(mensagens(medidas(7350.0, null, null))).containsExactly("O peso deve estar em kg, por exemplo 7,35");
        assertThat(mensagens(medidas(Double.NaN, null, null))).isNotEmpty()
                .containsOnly("O peso deve estar em kg, por exemplo 7,35");
    }

    @Test
    void comprimentoForaDaFaixaERecusado() {
        assertThat(mensagens(medidas(null, 19.9, null))).containsExactly("O comprimento deve estar em cm, por exemplo 66,5");
        assertThat(mensagens(medidas(null, 200.1, null))).containsExactly("O comprimento deve estar em cm, por exemplo 66,5");
    }

    @Test
    void perimetroForaDaFaixaERecusado() {
        assertThat(mensagens(medidas(null, null, 17.9))).containsExactly("O perímetro cefálico deve estar em cm, por exemplo 43,0");
        assertThat(mensagens(medidas(null, null, 65.1))).containsExactly("O perímetro cefálico deve estar em cm, por exemplo 43,0");
    }

    @Test
    void observacaoVaiAte1000CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(new MedicaoInput(HOJE, 7.0, null, null, "  " + "o".repeat(1000) + "  "))).isEmpty();
        assertThat(new MedicaoInput(HOJE, 7.0, null, null, " Na UBS ").observacao()).isEqualTo("Na UBS");
        assertThat(mensagens(new MedicaoInput(HOJE, 7.0, null, null, "o".repeat(1001))))
                .containsExactly("A observação pode ter até 1000 caracteres");
    }
}

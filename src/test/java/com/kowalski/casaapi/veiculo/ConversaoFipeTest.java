package com.kowalski.casaapi.veiculo;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversaoFipeTest {

    @Test
    void mesPorExtensoViraMesEAno() {
        assertThat(ConversaoFipe.mesReferencia("novembro de 2026")).isEqualTo("11/2026");
        assertThat(ConversaoFipe.mesReferencia(" Janeiro de 2027 ")).isEqualTo("01/2027");
    }

    @Test
    void marcoComOuSemAcento() {
        assertThat(ConversaoFipe.mesReferencia("março de 2026")).isEqualTo("03/2026");
        assertThat(ConversaoFipe.mesReferencia("marco de 2026")).isEqualTo("03/2026");
    }

    @Test
    void mesDesconhecidoFalha() {
        assertThatThrownBy(() -> ConversaoFipe.mesReferencia("brumário de 2026")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ConversaoFipe.mesReferencia(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void valorEmReaisViraNumero() {
        assertThat(ConversaoFipe.valor("R$ 59.777,00")).isEqualByComparingTo(new BigDecimal("59777.00"));
        assertThat(ConversaoFipe.valor("R$ 1.234.567,89")).isEqualByComparingTo(new BigDecimal("1234567.89"));
        assertThat(ConversaoFipe.valor("R$ 950,50")).isEqualByComparingTo(new BigDecimal("950.50"));
    }

    @Test
    void valorForaDoFormatoFalha() {
        assertThatThrownBy(() -> ConversaoFipe.valor("59777")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ConversaoFipe.valor(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void valorZeradoFalha() {
        assertThatThrownBy(() -> ConversaoFipe.valor("R$ 0,00")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Valor da FIPE precisa ser maior que zero: R$ 0,00");
    }
}

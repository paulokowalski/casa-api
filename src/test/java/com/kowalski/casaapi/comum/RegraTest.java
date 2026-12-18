package com.kowalski.casaapi.comum;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegraTest {

    @Test
    void exigirPassaQuandoACondicaoValeERecusaComAMensagemQuandoNaoVale() {
        assertThatCode(() -> Regra.exigir(true, "não usada")).doesNotThrowAnyException();
        assertThatThrownBy(() -> Regra.exigir(false, "A volta não pode ser antes da ida"))
                .isExactlyInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A volta não pode ser antes da ida");
    }

    @Test
    void exigirTextoRecusaNuloVazioEEmBranco() {
        assertThatCode(() -> Regra.exigirTexto("Ana", "não usada")).doesNotThrowAnyException();
        for (String semTexto : new String[]{null, "", "   "}) {
            assertThatThrownBy(() -> Regra.exigirTexto(semTexto, "O nome é obrigatório"))
                    .isExactlyInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("O nome é obrigatório");
        }
    }

    @Test
    void exigirInformadoRecusaSoONulo() {
        assertThatCode(() -> Regra.exigirInformado(0, "não usada")).doesNotThrowAnyException();
        assertThatThrownBy(() -> Regra.exigirInformado(null, "A pessoa é obrigatória"))
                .isExactlyInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A pessoa é obrigatória");
    }
}

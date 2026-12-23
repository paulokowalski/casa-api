package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.ConclusaoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemInput;
import com.kowalski.casaapi.veiculo.VeiculoDtos.FichaTecnica;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class CuidadoDtosTest {

    private static final String PROXIMA_KM_ZERO = "A próxima quilometragem precisa ser maior que zero";
    private static final String KM_ALTO_DEMAIS = "A quilometragem pode ir até 2.000.000";

    private static final String VALOR_NEGATIVO = "O valor não pode ser negativo";
    private static final String VALOR_INVALIDO = "Valor inválido (ex.: 1250.00)";
    private static final String DATA_FUTURA = "A data em que foi feito não pode ser depois de hoje";
    private static final String LINK_INVALIDO = "Link do manual inválido (ex.: https://www.montadora.com.br/manual.pdf)";

    private static FeitoInput feito(LocalDate data, String valor) {
        return new FeitoInput(data, valor == null ? null : new BigDecimal(valor));
    }

    private static ConclusaoInput conclusao(LocalDate feitoEm, String valor) {
        return new ConclusaoInput(null, null, feitoEm, valor == null ? null : new BigDecimal(valor));
    }

    private static FichaTecnica comManual(String link) {
        return new FichaTecnica(null, null, null, null, null, null, null, null, null, link);
    }

    private static CuidadoInput revisao(String nome, Integer km) {
        return new CuidadoInput(TipoDeCuidado.REVISAO, nome, HOJE, km);
    }

    @Test
    void cuidadoNosLimitesPassa() {
        assertThat(mensagens(revisao("a".repeat(60), 1))).isEmpty();
        assertThat(mensagens(revisao(null, 2_000_000))).isEmpty();
        assertThat(mensagens(new CuidadoInput(TipoDeCuidado.IPVA, null, HOJE, null))).isEmpty();
    }

    @Test
    void cuidadoForaDosLimitesERecusado() {
        assertThat(mensagens(new CuidadoInput(null, null, HOJE, null))).containsExactly("Escolha o tipo do cuidado");
        assertThat(mensagens(revisao("a".repeat(61), null))).containsExactly("O nome pode ter até 60 letras");
        assertThat(mensagens(revisao(null, 0))).containsExactly(PROXIMA_KM_ZERO);
        assertThat(mensagens(revisao(null, 2_000_001))).containsExactly(KM_ALTO_DEMAIS);
    }

    @Test
    void proximaVezPodeFicarVaziaMasNaoForaDosLimites() {
        assertThat(mensagens(new ConclusaoInput(null, null, null, null))).isEmpty();
        assertThat(mensagens(new ConclusaoInput(null, 0, null, null))).containsExactly(PROXIMA_KM_ZERO);
        assertThat(mensagens(new ConclusaoInput(null, 2_000_001, null, null))).containsExactly(KM_ALTO_DEMAIS);
    }

    @Test
    void quilometragemVaiDeZeroAoMaximo() {
        assertThat(mensagens(new QuilometragemInput(0))).isEmpty();
        assertThat(mensagens(new QuilometragemInput(2_000_000))).isEmpty();
        assertThat(mensagens(new QuilometragemInput(null))).containsExactly("Informe a quilometragem");
        assertThat(mensagens(new QuilometragemInput(-1))).containsExactly("A quilometragem não pode ser negativa");
        assertThat(mensagens(new QuilometragemInput(2_000_001))).containsExactly(KM_ALTO_DEMAIS);
    }

    @Test
    void quilometragemDaFichaTemOMesmoMaximo() {
        assertThat(mensagens(new FichaTecnica(null, null, null, null, null, null, null, 2_000_000, null, null))).isEmpty();
        assertThat(mensagens(new FichaTecnica(null, null, null, null, null, null, null, 2_000_001, null, null)))
                .containsExactly(KM_ALTO_DEMAIS);
    }

    @Test
    void feitoNosLimitesPassa() {
        assertThat(mensagens(feito(HOJE, null))).isEmpty();
        assertThat(mensagens(feito(HOJE.minusYears(5), "0"))).isEmpty();
        assertThat(mensagens(feito(HOJE, "99999999.99"))).isEmpty();
        assertThat(mensagens(conclusao(HOJE, "1250.00"))).isEmpty();
    }

    @Test
    void feitoForaDosLimitesERecusado() {
        assertThat(mensagens(feito(null, null))).containsExactly("Informe quando foi feito");
        assertThat(mensagens(feito(HOJE.plusDays(1), null))).containsExactly(DATA_FUTURA);
        assertThat(mensagens(feito(HOJE, "-0.01"))).containsExactly(VALOR_NEGATIVO);
        assertThat(mensagens(feito(HOJE, "100000000"))).containsExactly(VALOR_INVALIDO);
        assertThat(mensagens(feito(HOJE, "1.005"))).containsExactly(VALOR_INVALIDO);
    }

    @Test
    void conclusaoTemOsMesmosLimitesDoFeito() {
        assertThat(mensagens(conclusao(HOJE.plusDays(1), null))).containsExactly(DATA_FUTURA);
        assertThat(mensagens(conclusao(HOJE, "-1"))).containsExactly(VALOR_NEGATIVO);
        assertThat(mensagens(conclusao(HOJE, "1.005"))).containsExactly(VALOR_INVALIDO);
    }

    @Test
    void linkDoManualSoAceitaEnderecoDaWeb() {
        assertThat(mensagens(comManual(null))).isEmpty();
        assertThat(mensagens(comManual("https://exemplo.test/manual%202020.pdf?v=1"))).isEmpty();
        assertThat(mensagens(comManual("http://exemplo.test"))).isEmpty();
        assertThat(mensagens(comManual("javascript:alert(1)"))).containsExactly(LINK_INVALIDO);
        assertThat(mensagens(comManual("exemplo.test/manual.pdf"))).containsExactly(LINK_INVALIDO);
        assertThat(mensagens(comManual("https://exemplo.test/com espaco"))).containsExactly(LINK_INVALIDO);
        assertThat(mensagens(comManual("https://" + "a".repeat(492)))).isEmpty();
        assertThat(mensagens(comManual("https://" + "a".repeat(493))))
                .containsExactly("O link do manual pode ter até 500 letras");
    }
}

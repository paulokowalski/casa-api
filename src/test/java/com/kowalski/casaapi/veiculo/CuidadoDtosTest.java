package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.ProximaVezInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemInput;
import com.kowalski.casaapi.veiculo.VeiculoDtos.FichaTecnica;
import org.junit.jupiter.api.Test;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class CuidadoDtosTest {

    private static final String PROXIMA_KM_ZERO = "A próxima quilometragem precisa ser maior que zero";
    private static final String KM_ALTO_DEMAIS = "A quilometragem pode ir até 2.000.000";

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
        assertThat(mensagens(new ProximaVezInput(null, null))).isEmpty();
        assertThat(mensagens(new ProximaVezInput(null, 0))).containsExactly(PROXIMA_KM_ZERO);
        assertThat(mensagens(new ProximaVezInput(null, 2_000_001))).containsExactly(KM_ALTO_DEMAIS);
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
        assertThat(mensagens(new FichaTecnica(null, null, null, null, null, null, null, 2_000_000, null))).isEmpty();
        assertThat(mensagens(new FichaTecnica(null, null, null, null, null, null, null, 2_000_001, null)))
                .containsExactly(KM_ALTO_DEMAIS);
    }
}

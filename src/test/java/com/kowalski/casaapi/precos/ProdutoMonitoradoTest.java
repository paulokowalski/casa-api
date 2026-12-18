package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProdutoMonitoradoTest {

    private static final Instant AGORA = Instant.parse("2026-11-30T12:00:00Z");

    static ProdutoInput dados(String nome, Boolean ativo, BigDecimal alvo, BigDecimal minimo, Integer queda) {
        return new ProdutoInput(nome, ativo, "  iphone 17   pro max ", List.of("iPhone 17 Pro Max", "256 GB"),
                List.of("Vitrine"), alvo, minimo, queda);
    }

    @Test
    void novoProdutoComecaAtivoComQuedaPadraoETextoLimpo() {
        var p = ProdutoMonitorado.novo(dados("  iPhone  17 ", null, new BigDecimal("8999"), null, null), AGORA);

        assertThat(p.getNome()).isEqualTo("iPhone 17");
        assertThat(p.getTermoBusca()).isEqualTo("iphone 17 pro max");
        assertThat(p.isAtivo()).isTrue();
        assertThat(p.getQuedaPct()).isEqualTo((short) ProdutoMonitorado.QUEDA_PADRAO);
        assertThat(p.getDeveConter()).containsExactly("iphone 17 pro max", "256gb");
        assertThat(p.getNaoConter()).containsExactly("vitrine");
        assertThat(p.getCriadoEm()).isEqualTo(AGORA);
    }

    @Test
    void pausarMantemACriacaoEMudaAAtualizacao() {
        var p = ProdutoMonitorado.novo(dados("iPhone", true, null, null, 15), AGORA);
        Instant depois = AGORA.plusSeconds(60);

        p.atualizar(dados("iPhone", false, null, null, 15), depois);

        assertThat(p.isAtivo()).isFalse();
        assertThat(p.getQuedaPct()).isEqualTo((short) 15);
        assertThat(p.getCriadoEm()).isEqualTo(AGORA);
        assertThat(p.getAtualizadoEm()).isEqualTo(depois);
    }

    @Test
    void precoMinimoPrecisaFicarAbaixoDoAlvo() {
        assertThatThrownBy(() -> ProdutoMonitorado.novo(
                dados("iPhone", true, new BigDecimal("5000"), new BigDecimal("5000"), null), AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("menor que o preço-alvo");
    }
}

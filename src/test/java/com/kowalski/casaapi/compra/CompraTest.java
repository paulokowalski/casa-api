package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CompraTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 23, 12, 0);
    private final TipoLancamento nubank = TipoLancamento.builder().id(UUID.randomUUID()).nome("NUBANK").build();

    private DadosDaCompra dados(String valor, int parcelas) {
        return new DadosDaCompra("tv", new BigDecimal(valor), LocalDate.of(2026, 1, 31), parcelas, Login.pessoa(Login.ANA_ID, "ana"), nubank, null);
    }

    @Test
    void parcelasComecamNoMesSeguinteEOsCentavosQueSobramFicamNaPrimeira() {
        Compra compra = Compra.nova(dados("100.00", 3), AGORA, null, null);

        assertThat(compra.getNomeProduto()).isEqualTo("TV");
        assertThat(compra.nomeDaPessoa()).isEqualTo("ANA");
        assertThat(compra.nomeDoCartao()).isEqualTo("NUBANK");
        assertThat(compra.getDataCadastro()).isEqualTo(AGORA);
        assertThat(compra.getParcelas()).extracting(CompraParcela::getDataParcela).containsExactly(
                LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30));
        assertThat(compra.getParcelas()).extracting(CompraParcela::getValorParcela)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33"));
        assertThat(compra.getParcelas()).extracting(CompraParcela::valorQueFalta).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("66.66"), new BigDecimal("33.33"), BigDecimal.ZERO);
    }

    @Test
    void estornoParceladoDeixaOsCentavosQueSobramNaPrimeira() {
        Compra compra = Compra.nova(dados("-100.00", 3), AGORA, null, null);

        assertThat(compra.getParcelas()).extracting(CompraParcela::getValorParcela)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("-33.34"), new BigDecimal("-33.33"), new BigDecimal("-33.33"));
    }

    @Test
    void compraAVistaTemUmaParcelaComOValorInteiro() {
        Compra compra = Compra.nova(dados("99.99", 1), AGORA, null, null);

        assertThat(compra.getParcelas()).hasSize(1);
        assertThat(compra.getParcelas().getFirst().getValorParcela()).isEqualByComparingTo("99.99");
        assertThat(compra.getParcelas().getFirst().getDataParcela()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(compra.getParcelas().getFirst().valorQueFalta()).isEqualByComparingTo("0");
    }

    @Test
    void somaDasParcelasFechaOValorDaCompra() {
        for (String valor : new String[]{"100.00", "0.05", "1234.57", "-10.00"}) {
            for (int n = 1; n <= 12; n++) {
                Compra compra = Compra.nova(dados(valor, n), AGORA, null, null);
                assertThat(compra.getParcelas().stream().map(CompraParcela::getValorParcela).reduce(BigDecimal.ZERO, BigDecimal::add))
                        .as("%s em %dx", valor, n).isEqualByComparingTo(valor);
            }
        }
    }

    @Test
    void alterarRefazAsParcelas() {
        Compra compra = Compra.nova(dados("100.00", 3), AGORA, null, null);

        compra.alterar(dados("50.00", 2));

        assertThat(compra.getParcelas()).extracting(CompraParcela::getNumeroParcela).containsExactly(1, 2);
        assertThat(compra.getParcelas()).allSatisfy(p -> assertThat(p.getValorParcela()).isEqualByComparingTo("25.00"));
    }

    @Test
    void valorQueFaltaDepoisDeCadaParcela() {
        Compra compra = Compra.nova(dados("300.00", 3), AGORA, null, null);

        assertThat(compra.getParcelas()).extracting(CompraParcela::valorQueFalta).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("200"), new BigDecimal("100"), BigDecimal.ZERO);
        assertThat(compra.getParcelas().getLast().isUltimaParcela()).isTrue();
    }

    private DadosDaCompra dadosEm(LocalDate dataCompra, int parcelas) {
        return new DadosDaCompra("tv", new BigDecimal("100.00"), dataCompra, parcelas, Login.pessoa(Login.ANA_ID, "ana"), nubank, null);
    }

    @Test
    void compraDeDezembroTemAPrimeiraParcelaEmJaneiroDoAnoSeguinte() {
        Compra compra = Compra.nova(dadosEm(LocalDate.of(2026, 12, 15), 2), AGORA, null, null);

        assertThat(compra.getParcelas()).extracting(CompraParcela::getDataParcela)
                .containsExactly(LocalDate.of(2027, 1, 15), LocalDate.of(2027, 2, 15));
    }

    @Test
    void compraDe31DeJaneiroEmAnoBissextoVenceEm29DeFevereiro() {
        Compra compra = Compra.nova(dadosEm(LocalDate.of(2028, 1, 31), 1), AGORA, null, null);

        assertThat(compra.getParcelas().getFirst().getDataParcela()).isEqualTo(LocalDate.of(2028, 2, 29));
    }

    @Test
    void novaGuardaQuemCadastrouEADivisao() {
        UUID divisao = UUID.randomUUID();
        Compra compra = Compra.nova(dados("100.00", 1), AGORA, Login.pessoa(Login.BRUNO_ID, "bruno"), divisao);

        assertThat(compra.getDivisaoId()).isEqualTo(divisao);
        assertThat(compra.foiCadastradaPor(Login.BRUNO_ID)).isTrue();
        assertThat(compra.foiCadastradaPor(Login.ANA_ID)).isFalse();
    }

    @Test
    void compraSemQuemCadastrouNaoFoiCadastradaPorNinguem() {
        Compra compra = Compra.nova(dados("100.00", 1), AGORA, null, null);

        assertThat(compra.foiCadastradaPor(Login.ANA_ID)).isFalse();
    }

    @Test
    void alterarMantemDataDeCadastroQuemCadastrouEDivisao() {
        UUID divisao = UUID.randomUUID();
        Compra compra = Compra.nova(dados("100.00", 1), AGORA, Login.pessoa(Login.BRUNO_ID, "bruno"), divisao);

        compra.alterar(dados("80.00", 2));

        assertThat(compra.getDataCadastro()).isEqualTo(AGORA);
        assertThat(compra.getDivisaoId()).isEqualTo(divisao);
        assertThat(compra.foiCadastradaPor(Login.BRUNO_ID)).isTrue();
    }

    @Test
    void valorQueFaltaDoEstornoParceladoENegativo() {
        Compra compra = Compra.nova(dados("-100.00", 3), AGORA, null, null);

        assertThat(compra.getParcelas()).extracting(CompraParcela::valorQueFalta).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("-66.66"), new BigDecimal("-33.33"), BigDecimal.ZERO);
    }
}

package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.FichaTecnica;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VeiculoTest {

    static final Instant AGORA = Instant.parse("2026-11-30T12:00:00Z");
    static final ConsultaFipe AMAROK = new ConsultaFipe("005329-5", "2011-3", "VW - VolksWagen", "AMAROK CD2.0",
            2011, "Diesel", new BigDecimal("59777.00"), "11/2026");

    static VeiculoInput entrada(String apelido, FichaTecnica ficha) {
        return new VeiculoInput(apelido, "005329-5", "2011-3", ficha);
    }

    @Test
    void novoGuardaOsDadosDaFipeEAFichaLimpa() {
        var ficha = new FichaTecnica("abc-1d23", "  Prata ", "2.0   turbo", 180, "Automático", new BigDecimal("9.5"),
                null, 45000, " ", "https://exemplo.test/manual.pdf");
        var veiculo = Veiculo.novo(entrada("  Carro   da família ", ficha), AMAROK, AGORA);

        assertThat(veiculo.getApelido()).isEqualTo("Carro da família");
        assertThat(veiculo.getMarca()).isEqualTo("VW - VolksWagen");
        assertThat(veiculo.getAno()).isEqualTo((short) 2011);
        assertThat(veiculo.getCombustivel()).isEqualTo("Diesel");
        assertThat(veiculo.getPlaca()).isEqualTo("ABC1D23");
        assertThat(veiculo.getCor()).isEqualTo("Prata");
        assertThat(veiculo.getMotor()).isEqualTo("2.0 turbo");
        assertThat(veiculo.getPotenciaCv()).isEqualTo((short) 180);
        assertThat(veiculo.getObservacoes()).isNull();
        assertThat(veiculo.getManualUrl()).isEqualTo("https://exemplo.test/manual.pdf");
        assertThat(veiculo.getCriadoEm()).isEqualTo(AGORA);
    }

    @Test
    void apelidoEmBrancoERecusado() {
        assertThatThrownBy(() -> Veiculo.novo(entrada("   ", null), AMAROK, AGORA))
                .hasMessage("Informe um nome para o carro");
    }

    @Test
    void semFichaFicaTudoVazio() {
        var veiculo = Veiculo.novo(entrada("Carro", null), AMAROK, AGORA);

        assertThat(veiculo.getPlaca()).isNull();
        assertThat(veiculo.getObservacoes()).isNull();
    }

    @Test
    void trocarOCodigoSemConsultarAFipeNaoPassa() {
        var veiculo = Veiculo.novo(entrada("Carro", null), AMAROK, AGORA);
        var outro = new VeiculoInput("Carro", "001234-5", "2020-1", null);

        assertThat(veiculo.mudaIdentificacao(outro)).isTrue();
        assertThatThrownBy(() -> veiculo.atualizar(outro, AGORA)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void identificarComAFipeNovaLiberaATroca() {
        var veiculo = Veiculo.novo(entrada("Carro", null), AMAROK, AGORA);
        var outro = new VeiculoInput("Carro novo", "001234-5", "2020-1", null);
        veiculo.identificar(new ConsultaFipe("001234-5", "2020-1", "Fiat", "Uno", 2020, "Flex",
                new BigDecimal("40000.00"), "11/2026"));
        veiculo.atualizar(outro, AGORA);

        assertThat(veiculo.getCodigoFipe()).isEqualTo("001234-5");
        assertThat(veiculo.getModelo()).isEqualTo("Uno");
        assertThat(veiculo.getApelido()).isEqualTo("Carro novo");
    }

    @Test
    void zeroKmCabeNoAno() {
        var zero = new ConsultaFipe("005329-5", "32000-1", "VW", "Polo", 32000, "Flex", BigDecimal.TEN, "11/2026");
        var veiculo = Veiculo.novo(new VeiculoInput("Novo", "005329-5", "32000-1", null), zero, AGORA);

        assertThat(veiculo.getAno()).isEqualTo((short) 32000);
    }
}

package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.ProximaVezInput;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static com.kowalski.casaapi.veiculo.QuilometragemTest.CARRO;
import static com.kowalski.casaapi.veiculo.QuilometragemTest.HOJE;
import static com.kowalski.casaapi.veiculo.QuilometragemTest.de;
import static com.kowalski.casaapi.veiculo.QuilometragemTest.registro;
import static com.kowalski.casaapi.veiculo.SituacaoDoCuidado.EM_DIA;
import static com.kowalski.casaapi.veiculo.SituacaoDoCuidado.PROXIMO;
import static com.kowalski.casaapi.veiculo.SituacaoDoCuidado.SEM_PROXIMA;
import static com.kowalski.casaapi.veiculo.SituacaoDoCuidado.VENCIDO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CuidadoTest {

    static final Instant AGORA = Instant.parse("2026-12-23T12:00:00Z");
    static final Quilometragem SEM_KM = de();

    static Cuidado ipva(LocalDate proxima) {
        return Cuidado.novo(CARRO, new CuidadoInput(TipoDeCuidado.IPVA, null, proxima, null), AGORA);
    }

    static Cuidado revisao(LocalDate proxima, Integer km) {
        return Cuidado.novo(CARRO, new CuidadoInput(TipoDeCuidado.REVISAO, null, proxima, km), AGORA);
    }

    @Test
    void oTituloEONomeLivreOuODoTipo() {
        assertThat(ipva(HOJE).titulo()).isEqualTo("IPVA");
        assertThat(revisao(HOJE, null).titulo()).isEqualTo("Revisão");
        var oleo = Cuidado.novo(CARRO, new CuidadoInput(TipoDeCuidado.REVISAO, "  Troca   de óleo ", HOJE, null), AGORA);
        assertThat(oleo.titulo()).isEqualTo("Troca de óleo");
    }

    @Test
    void outroPrecisaDeNome() {
        assertThatThrownBy(() -> Cuidado.novo(CARRO, new CuidadoInput(TipoDeCuidado.OUTRO, "  ", HOJE, null), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Dê um nome ao cuidado");
    }

    @Test
    void precisaDeUmaProximaVez() {
        assertThatThrownBy(() -> ipva(null)).isInstanceOf(RegraDeNegocioException.class).hasMessage("Informe a próxima data");
        assertThatThrownBy(() -> revisao(null, null)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe a próxima data ou a próxima quilometragem");
        assertThat(revisao(null, 50_000).getProximaKm()).isEqualTo(50_000);
    }

    @Test
    void quilometragemSoNaRevisao() {
        assertThatThrownBy(() -> Cuidado.novo(CARRO, new CuidadoInput(TipoDeCuidado.SEGURO, null, HOJE, 50_000), AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Só a revisão vence por quilometragem");
    }

    @Test
    void alterarTrocaOsDadosEMantemQuandoFoiFeito() {
        var cuidado = ipva(HOJE);
        cuidado.concluir(new ProximaVezInput(HOJE.plusYears(1), null), HOJE, SEM_KM, AGORA);

        cuidado.alterar(new CuidadoInput(TipoDeCuidado.OUTRO, "Pneus", HOJE.plusDays(90), null), AGORA.plusSeconds(5));

        assertThat(cuidado.titulo()).isEqualTo("Pneus");
        assertThat(cuidado.getProximaData()).isEqualTo(HOJE.plusDays(90));
        assertThat(cuidado.getFeitoEm()).isEqualTo(HOJE);
        assertThat(cuidado.getCriadoEm()).isEqualTo(AGORA);
        assertThat(cuidado.getAtualizadoEm()).isEqualTo(AGORA.plusSeconds(5));
    }

    @Test
    void feitoGuardaODiaEAProximaVez() {
        var cuidado = revisao(HOJE, 45_000);

        cuidado.concluir(new ProximaVezInput(HOJE.plusYears(1), 55_000), HOJE, de(registro(HOJE, 45_100)), AGORA);

        assertThat(cuidado.getFeitoEm()).isEqualTo(HOJE);
        assertThat(cuidado.getProximaData()).isEqualTo(HOJE.plusYears(1));
        assertThat(cuidado.getProximaKm()).isEqualTo(55_000);
    }

    @Test
    void feitoSemProximaVezFicaSemProxima() {
        var cuidado = ipva(HOJE.minusDays(3));

        cuidado.concluir(new ProximaVezInput(null, null), HOJE, SEM_KM, AGORA);

        assertThat(cuidado.situacao(HOJE, SEM_KM)).isEqualTo(SEM_PROXIMA);
    }

    @Test
    void feitoRecusaProximaVezQueJaPassou() {
        assertThatThrownBy(() -> ipva(HOJE).concluir(new ProximaVezInput(HOJE, null), HOJE, SEM_KM, AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A próxima data precisa ser depois de hoje");
        var quilometragem = de(registro(HOJE, 45_000));
        assertThatThrownBy(() -> revisao(HOJE, null).concluir(new ProximaVezInput(null, 45_000), HOJE, quilometragem, AGORA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A próxima quilometragem precisa ser maior que a atual (45.000 km)");
        assertThatThrownBy(() -> ipva(HOJE).concluir(new ProximaVezInput(null, 50_000), HOJE, SEM_KM, AGORA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Só a revisão vence por quilometragem");
    }

    @Test
    void situacaoPelaData() {
        assertThat(ipva(HOJE.minusDays(1)).situacao(HOJE, SEM_KM)).isEqualTo(VENCIDO);
        assertThat(ipva(HOJE).situacao(HOJE, SEM_KM)).isEqualTo(PROXIMO);
        assertThat(ipva(HOJE.plusDays(30)).situacao(HOJE, SEM_KM)).isEqualTo(PROXIMO);
        assertThat(ipva(HOJE.plusDays(31)).situacao(HOJE, SEM_KM)).isEqualTo(EM_DIA);
    }

    @Test
    void situacaoPelaQuilometragem() {
        var atual = de(registro(HOJE, 45_000));
        assertThat(revisao(null, 45_000).situacao(HOJE, atual)).isEqualTo(VENCIDO);
        assertThat(revisao(null, 46_000).situacao(HOJE, atual)).isEqualTo(PROXIMO);
        assertThat(revisao(null, 46_001).situacao(HOJE, atual)).isEqualTo(EM_DIA);
        assertThat(revisao(null, 46_000).situacao(HOJE, SEM_KM)).isEqualTo(EM_DIA);
    }

    @Test
    void situacaoPelaPrevisaoDaMedia() {
        var cemPorDia = de(registro(HOJE.minusDays(100), 35_000), registro(HOJE, 45_000));
        assertThat(revisao(null, 48_000).situacao(HOJE, cemPorDia)).isEqualTo(PROXIMO);
        assertThat(revisao(null, 48_001).situacao(HOJE, cemPorDia)).isEqualTo(EM_DIA);
    }

    @Test
    void valeOQueVierPrimeiro() {
        var atual = de(registro(HOJE, 45_000));
        assertThat(revisao(HOJE.minusDays(1), 80_000).situacao(HOJE, atual)).isEqualTo(VENCIDO);
        assertThat(revisao(HOJE.plusDays(200), 44_000).situacao(HOJE, atual)).isEqualTo(VENCIDO);
        assertThat(revisao(HOJE.plusDays(200), 45_500).situacao(HOJE, atual)).isEqualTo(PROXIMO);
        assertThat(revisao(HOJE.plusDays(5), 80_000).situacao(HOJE, atual)).isEqualTo(PROXIMO);
    }

    @Test
    void situacaoPorKmNaoOlhaAData() {
        var atual = de(registro(HOJE, 45_000));
        var ontem = HOJE.minusDays(1);
        assertThat(revisao(ontem, 45_500).situacaoPorKm(HOJE, atual)).isEqualTo(PROXIMO);
        assertThat(revisao(HOJE.plusDays(200), 45_000).situacaoPorKm(HOJE, atual)).isEqualTo(VENCIDO);
        assertThat(revisao(ontem, 60_000).situacaoPorKm(HOJE, atual)).isEqualTo(EM_DIA);
        assertThat(ipva(ontem).situacaoPorKm(HOJE, atual)).isEqualTo(SEM_PROXIMA);
    }
}

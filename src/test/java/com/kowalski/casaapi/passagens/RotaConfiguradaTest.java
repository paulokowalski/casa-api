package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static com.kowalski.casaapi.passagens.RotasDeTeste.HOJE;
import static com.kowalski.casaapi.passagens.RotasDeTeste.comIdas;
import static com.kowalski.casaapi.passagens.RotasDeTeste.comPeriodo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RotaConfiguradaTest {

    private static final RotaConfigurada BASE = comPassageiros(1, 1, 0, 0, 0);

    private static RotaConfigurada comPassageiros(Integer escalas, int adultos, int criancas, int assento, int colo) {
        return new RotaConfigurada("Rota Teste", true, List.of("AAA"), List.of("BBB"), List.of(), null, true, null, escalas, 25,
                adultos, criancas, assento, colo);
    }

    private static void recusa(Runnable acao, String mensagem) {
        assertThatThrownBy(acao::run).isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
    }

    @Test
    void rotaGravadaAntesDeExistiremTodosOsCamposUsaOsPadroes() {
        RotaConfigurada lida = JsonMapper.shared().readValue("""
                {"id":3,"nome":"Antiga","origem":["AAA"],"destino":["BBB"],"datas":null,
                 "janela":{"inicio":"2027-01-01","fim":"2027-01-31"}}""", RotaConfigurada.class);
        assertThat(lida.ativa()).isTrue();
        assertThat(lida.datas()).isEmpty();
        assertThat(lida.janela().passoDias()).isEqualTo(1);
        assertThat(List.of(lida.quedaPct(), lida.adultos(), lida.criancas(), lida.bebesAssento(), lida.bebesColo()))
                .containsExactly(25, 1, 0, 0, 0);
        assertThat(lida.maxEscalas()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"2,1,0,0,0", ",1,0,0,0", "1,2,0,0,0", "1,1,1,0,0", "1,1,0,1,0", "1,1,0,0,1"})
    void cadaPassageiroEAsEscalasMudamOPreco(Integer escalas, int adultos, int criancas, int assento, int colo) {
        assertThat(comPassageiros(escalas, adultos, criancas, assento, colo).buscaOMesmoPrecoQue(BASE)).isFalse();
    }

    @Test
    void nomeAlvoQuedaPausaEDatasNaoMudamOPreco() {
        RotaConfigurada outra = new RotaConfigurada("Outro nome", false, List.of("CCC"), List.of("DDD"),
                comIdas(HOJE).datas(), null, false, 500, 1, 40, 1, 0, 0, 0);
        assertThat(outra.buscaOMesmoPrecoQue(BASE)).isTrue();
    }

    @Test
    void rotaNovaSoAceitaDataDepoisDeHoje() {
        assertThatCode(() -> comIdas(HOJE.plusDays(1)).exigirDatasFuturas(HOJE)).doesNotThrowAnyException();
        assertThatCode(() -> comPeriodo(HOJE.minusDays(5), HOJE.plusDays(1), 1, null, null).exigirDatasFuturas(HOJE))
                .doesNotThrowAnyException();
        recusa(() -> comIdas(HOJE.plusDays(1), HOJE).exigirDatasFuturas(HOJE), "A ida precisa ser depois de hoje");
        recusa(() -> comPeriodo(HOJE.minusDays(5), HOJE, 1, null, null).exigirDatasFuturas(HOJE),
                "O período precisa terminar depois de hoje");
    }

    @Test
    void naEdicaoADataPassadaQueJaEstavaNaRotaEAceitaEANovaNao() {
        RotaConfigurada atual = comIdas(HOJE.minusDays(3), HOJE.plusDays(9));
        assertThatCode(() -> comIdas(HOJE.minusDays(3), HOJE.plusDays(20)).exigirDatasNovasNoFuturo(HOJE, atual))
                .doesNotThrowAnyException();
        recusa(() -> comIdas(HOJE.minusDays(3), HOJE.minusDays(2)).exigirDatasNovasNoFuturo(HOJE, atual),
                "A ida precisa ser depois de hoje");
    }

    @Test
    void naEdicaoOFimPassadoSoEAceitoSeForOMesmoPeriodo() {
        RotaConfigurada atual = comPeriodo(HOJE.minusDays(30), HOJE.minusDays(3), 1, null, null);
        assertThatCode(() -> comPeriodo(HOJE.minusDays(20), HOJE.minusDays(3), 1, null, null).exigirDatasNovasNoFuturo(HOJE, atual))
                .doesNotThrowAnyException();
        recusa(() -> comPeriodo(HOJE.minusDays(30), HOJE.minusDays(2), 1, null, null).exigirDatasNovasNoFuturo(HOJE, atual),
                "O período precisa terminar depois de hoje");
        recusa(() -> comPeriodo(HOJE.minusDays(30), HOJE.minusDays(3), 1, null, null)
                .exigirDatasNovasNoFuturo(HOJE, comIdas(HOJE.minusDays(3))), "O período precisa terminar depois de hoje");
    }
}

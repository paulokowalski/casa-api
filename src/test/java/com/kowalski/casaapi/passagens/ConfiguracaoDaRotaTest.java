package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Data;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Janela;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfiguracaoDaRotaTest {


    private static RotaPassagemInput rota(List<String> origem, List<String> destino, List<Data> datas, Janela janela) {
        return new RotaPassagemInput("  Fortaleza   - SP ", null, origem, destino, datas, janela, 1000, 1, null, null, null, null, null);
    }

    private static RotaPassagemInput comPassageiros(int adultos, int criancas, int bebesAssento, int bebesColo) {
        return new RotaPassagemInput("Família", null, List.of("FOR"), List.of("GRU"),
                List.of(new Data(LocalDate.of(2027, 9, 12), null)), null, null, 1, null,
                adultos, criancas, bebesAssento, bebesColo);
    }

    @Test
    void criancasEBebes() {
        RotaConfigurada cfg = ConfiguracaoDaRota.validar(comPassageiros(2, 1, 0, 1));
        assertEquals(2, cfg.adultos());
        assertEquals(1, cfg.criancas());
        assertEquals(0, cfg.bebesAssento());
        assertEquals(1, cfg.bebesColo());
        assertThrows(RegraDeNegocioException.class, () -> ConfiguracaoDaRota.validar(comPassageiros(1, 0, 0, 2)));
        assertThrows(RegraDeNegocioException.class, () -> ConfiguracaoDaRota.validar(comPassageiros(5, 3, 2, 0)));
    }

    @Test
    void normalizaEPreencheOsPadroes() {
        RotaConfigurada cfg = ConfiguracaoDaRota.validar(rota(List.of(" for "), List.of("gru", "CGH", "GRU"),
                List.of(new Data(LocalDate.of(2027, 9, 12), LocalDate.of(2027, 9, 18))), null));
        assertEquals("Fortaleza - SP", cfg.nome());
        assertEquals(List.of("FOR"), cfg.origem());
        assertEquals(List.of("GRU", "CGH"), cfg.destino());
        assertEquals(true, cfg.ativa());
        assertEquals(false, cfg.somenteIda());
        assertEquals(25, cfg.quedaPct());
        assertEquals(1, cfg.adultos());
        assertEquals(0, cfg.criancas());
        assertEquals(0, cfg.bebesColo());
    }

    @Test
    void soIdaQuandoNaoHaVolta() {
        RotaConfigurada cfg = ConfiguracaoDaRota.validar(rota(List.of("GRU"), List.of("FOR"),
                List.of(new Data(LocalDate.of(2027, 9, 18), null)), null));
        assertTrue(cfg.somenteIda());
    }

    @Test
    void janelaComDuracaoEIdaEVolta() {
        RotaConfigurada cfg = ConfiguracaoDaRota.validar(rota(List.of("GRU"), List.of("LIS"), null,
                new Janela(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31), 2, List.of(7, 10), List.of(4, 4, 0))));
        assertEquals(false, cfg.somenteIda());
        assertEquals(List.of(0, 4), cfg.janela().diasSemana());
    }

    private static JsonNode jsonGravado(RotaPassagemInput in) {
        return JsonMapper.shared().readTree(JsonMapper.shared().writeValueAsString(ConfiguracaoDaRota.validar(in)));
    }

    @Test
    void jsonGravadoComDatasFixasTemTodosOsCamposDoRobo() {
        JsonNode json = jsonGravado(rota(List.of("FOR"), List.of("GRU"),
                List.of(new Data(LocalDate.of(2027, 9, 12), LocalDate.of(2027, 9, 18)),
                        new Data(LocalDate.of(2027, 10, 1), null)), null));

        assertEquals(JsonMapper.shared().readTree("""
                {"nome":"Fortaleza - SP","ativa":true,"origem":["FOR"],"destino":["GRU"],
                 "datas":[{"ida":"2027-09-12","volta":"2027-09-18"},{"ida":"2027-10-01","volta":null}],
                 "janela":null,"somenteIda":false,"precoAlvo":1000,"maxEscalas":1,"quedaPct":25,
                 "adultos":1,"criancas":0,"bebesAssento":0,"bebesColo":0}"""), json);
    }

    @Test
    void jsonGravadoComPeriodoCompletoTemDuracaoEDiasDaSemana() {
        JsonNode json = jsonGravado(rota(List.of("GRU"), List.of("LIS"), null,
                new Janela(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31), 2, List.of(7, 10), List.of(4, 4, 0))));

        assertEquals(JsonMapper.shared().readTree("""
                {"inicio":"2027-03-01","fim":"2027-03-31","passoDias":2,"duracao":[7,10],"diasSemana":[0,4]}"""),
                json.get("janela"));
        assertEquals(JsonMapper.shared().readTree("[]"), json.get("datas"));
    }

    @Test
    void jsonGravadoComPeriodoSimplesNaoTemDuracaoNemDiasDaSemana() {
        JsonNode json = jsonGravado(rota(List.of("GRU"), List.of("LIS"), null,
                new Janela(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31), null, null, List.of())));

        assertEquals(JsonMapper.shared().readTree("""
                {"inicio":"2027-03-01","fim":"2027-03-31","passoDias":1}"""), json.get("janela"));
        assertTrue(json.get("somenteIda").asBoolean());
    }

    private static RotaConfigurada comDuracao(List<Integer> duracao) {
        return ConfiguracaoDaRota.validar(rota(List.of("GRU"), List.of("LIS"), null,
                new Janela(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31), 1, duracao, null)));
    }

    private static void recusaDuracao(List<Integer> duracao, String mensagem) {
        assertThatThrownBy(() -> comDuracao(duracao)).isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
    }

    @Test
    void duracaoPrecisaTerMinimoEMaximo() {
        recusaDuracao(List.of(7), "Duração da viagem: informe o mínimo e o máximo de dias");
        recusaDuracao(List.of(1, 2, 3), "Duração da viagem: informe o mínimo e o máximo de dias");
    }

    @Test
    void duracaoComValorNuloDaMensagemEmVezDeErroInterno() {
        recusaDuracao(Arrays.asList(7, null), "Duração da viagem: informe o mínimo e o máximo de dias");
        recusaDuracao(Arrays.asList(null, 7), "Duração da viagem: informe o mínimo e o máximo de dias");
    }

    @Test
    void duracaoForaDeUmASessentaDiasERecusada() {
        recusaDuracao(List.of(0, 10), "Duração mínima deve ficar entre 1 e 60");
        recusaDuracao(List.of(7, 61), "Duração máxima deve ficar entre 1 e 60");
    }

    @Test
    void duracaoNosLimitesEIgualEAceita() {
        assertEquals(List.of(1, 60), comDuracao(List.of(1, 60)).janela().duracao());
        assertEquals(List.of(5, 5), comDuracao(List.of(5, 5)).janela().duracao());
    }

    @Test
    void duracaoMaximaMenorQueAMinimaERecusada() {
        recusaDuracao(List.of(10, 7), "A duração máxima não pode ser menor que a mínima");
    }

    @Test
    void duracaoVaziaEhSoIda() {
        RotaConfigurada cfg = comDuracao(List.of());
        assertNull(cfg.janela().duracao());
        assertTrue(cfg.somenteIda());
    }

    @Test
    void recusaDadosInvalidos() {
        Data ok = new Data(LocalDate.of(2027, 9, 12), null);
        assertThrows(RegraDeNegocioException.class, () -> ConfiguracaoDaRota.validar(
                rota(List.of("FORT"), List.of("GRU"), List.of(ok), null)));
        assertThrows(RegraDeNegocioException.class, () -> ConfiguracaoDaRota.validar(
                rota(List.of("GRU"), List.of("GRU"), List.of(ok), null)));
        assertThrows(RegraDeNegocioException.class, () -> ConfiguracaoDaRota.validar(
                rota(List.of("FOR"), List.of("GRU"),
                        List.of(new Data(LocalDate.of(2027, 9, 12), LocalDate.of(2027, 9, 10))), null)));
        assertThrows(RegraDeNegocioException.class, () -> ConfiguracaoDaRota.validar(
                rota(List.of("FOR"), List.of("GRU"), List.of(ok),
                        new Janela(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 2), 1, null, null))));
        assertThrows(RegraDeNegocioException.class, () -> ConfiguracaoDaRota.validar(
                rota(List.of("FOR"), List.of("GRU"), List.of(), null)));
    }
}

package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.RotaPassagemInput.Data;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Janela;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class RotaPassagemInputTest {

    static final Data IDA_AMANHA = new Data(HOJE.plusDays(1), null);

    static RotaPassagemInput comDatas(List<Data> datas) {
        return new RotaPassagemInput("FOR-GRU", null, List.of("FOR"), List.of("GRU"), datas, null,
                null, null, null, null, null, null, null);
    }

    static RotaPassagemInput comJanela(Janela janela) {
        return new RotaPassagemInput("FOR-GRU", null, List.of("FOR"), List.of("GRU"), null, janela,
                null, null, null, null, null, null, null);
    }

    static RotaPassagemInput comNumeros(Integer precoAlvo, Integer maxEscalas, Integer quedaPct, Integer adultos,
                                        Integer criancas, Integer bebesAssento, Integer bebesColo) {
        return new RotaPassagemInput("FOR-GRU", null, List.of("FOR"), List.of("GRU"), List.of(IDA_AMANHA), null,
                precoAlvo, maxEscalas, quedaPct, adultos, criancas, bebesAssento, bebesColo);
    }

    static RotaPassagemInput comNome(String nome) {
        return new RotaPassagemInput(nome, null, List.of("FOR"), List.of("GRU"), List.of(IDA_AMANHA), null,
                null, null, null, null, null, null, null);
    }

    static Janela janela(LocalDate inicio, LocalDate fim, Integer passoDias, List<Integer> diasSemana) {
        return new Janela(inicio, fim, passoDias, null, diasSemana);
    }

    @Test
    void rotaComDatasOuComJanelaPassa() {
        assertThat(mensagens(comDatas(List.of(IDA_AMANHA)))).isEmpty();
        assertThat(mensagens(comJanela(janela(HOJE, HOJE.plusDays(30), 2, List.of(0, 6))))).isEmpty();
        assertThat(mensagens(comNumeros(1, 0, 1, 1, 0, 0, 0))).isEmpty();
        assertThat(mensagens(comNumeros(1_000_000, 3, 90, 9, 8, 8, 8))).isEmpty();
    }

    @Test
    void nomeVaiAte80LetrasSemOsEspacosRepetidos() {
        assertThat(comNome("  Fortaleza   - SP ").nome()).isEqualTo("Fortaleza - SP");
        assertThat(mensagens(comNome("  " + "n".repeat(40) + "    " + "n".repeat(39) + "  "))).isEmpty();
        assertThat(mensagens(comNome("n".repeat(81)))).containsExactly("Informe um nome de até 80 letras");
    }

    @Test
    void semNomeERecusado() {
        assertThat(mensagens(comNome(null))).containsExactly("Informe um nome de até 80 letras");
        assertThat(mensagens(comNome("   "))).containsExactly("Informe um nome de até 80 letras");
    }

    @Test
    void idaPrecisaExistirESerDepoisDeHoje() {
        assertThat(mensagens(comDatas(List.of(new Data(null, null))))).containsExactly("Informe a data de ida");
        assertThat(mensagens(comDatas(Collections.singletonList(null)))).containsExactly("Informe a data de ida");
        assertThat(mensagens(comDatas(List.of(new Data(HOJE, null))))).containsExactly("A ida precisa ser depois de hoje");
    }

    @Test
    void noMaximo20Datas() {
        assertThat(mensagens(comDatas(Collections.nCopies(20, IDA_AMANHA)))).isEmpty();
        assertThat(mensagens(comDatas(Collections.nCopies(21, IDA_AMANHA)))).containsExactly("No máximo 20 datas");
    }

    @Test
    void janelaPrecisaDeInicioEFimDepoisDeHoje() {
        assertThat(mensagens(comJanela(janela(null, HOJE.plusDays(5), null, null))))
                .containsExactly("Informe o início e o fim do período");
        assertThat(mensagens(comJanela(janela(HOJE, null, null, null))))
                .containsExactly("Informe o início e o fim do período");
        assertThat(mensagens(comJanela(janela(HOJE.minusDays(5), HOJE, null, null))))
                .containsExactly("O período precisa terminar depois de hoje");
    }

    @Test
    void intervaloEntreIdasVaiDe1A30() {
        assertThat(mensagens(comJanela(janela(HOJE, HOJE.plusDays(5), 30, null)))).isEmpty();
        assertThat(mensagens(comJanela(janela(HOJE, HOJE.plusDays(5), 0, null))))
                .containsExactly("Intervalo entre idas deve ficar entre 1 e 30");
        assertThat(mensagens(comJanela(janela(HOJE, HOJE.plusDays(5), 31, null))))
                .containsExactly("Intervalo entre idas deve ficar entre 1 e 30");
    }

    @Test
    void diaDaSemanaVaiDe0A6ENaoPodeSerNulo() {
        List<Integer> comNulo = new ArrayList<>(List.of(1));
        comNulo.add(null);
        assertThat(mensagens(comJanela(janela(HOJE, HOJE.plusDays(5), null, comNulo))))
                .containsExactly("Dia da semana inválido (use de 0 = segunda a 6 = domingo)");
        assertThat(mensagens(comJanela(janela(HOJE, HOJE.plusDays(5), null, List.of(-1)))))
                .containsExactly("Dia da semana deve ficar entre 0 e 6");
        assertThat(mensagens(comJanela(janela(HOJE, HOJE.plusDays(5), null, List.of(7)))))
                .containsExactly("Dia da semana deve ficar entre 0 e 6");
    }

    @Test
    void precoAlvoVaiDe1AUmMilhao() {
        assertThat(mensagens(comNumeros(0, null, null, null, null, null, null)))
                .containsExactly("Preço-alvo deve ficar entre 1 e 1000000");
        assertThat(mensagens(comNumeros(1_000_001, null, null, null, null, null, null)))
                .containsExactly("Preço-alvo deve ficar entre 1 e 1000000");
    }

    @Test
    void maximoDeEscalasVaiDe0A3() {
        assertThat(mensagens(comNumeros(null, -1, null, null, null, null, null)))
                .containsExactly("Máximo de escalas deve ficar entre 0 e 3");
        assertThat(mensagens(comNumeros(null, 4, null, null, null, null, null)))
                .containsExactly("Máximo de escalas deve ficar entre 0 e 3");
    }

    @Test
    void quedaParaAlertaVaiDe1A90() {
        assertThat(mensagens(comNumeros(null, null, 0, null, null, null, null)))
                .containsExactly("Queda para alerta (%) deve ficar entre 1 e 90");
        assertThat(mensagens(comNumeros(null, null, 91, null, null, null, null)))
                .containsExactly("Queda para alerta (%) deve ficar entre 1 e 90");
    }

    @Test
    void passageirosFicamNasFaixas() {
        assertThat(mensagens(comNumeros(null, null, null, 0, null, null, null))).containsExactly("Adultos deve ficar entre 1 e 9");
        assertThat(mensagens(comNumeros(null, null, null, 10, null, null, null))).containsExactly("Adultos deve ficar entre 1 e 9");
        assertThat(mensagens(comNumeros(null, null, null, null, -1, null, null))).containsExactly("Crianças deve ficar entre 0 e 8");
        assertThat(mensagens(comNumeros(null, null, null, null, 9, null, null))).containsExactly("Crianças deve ficar entre 0 e 8");
        assertThat(mensagens(comNumeros(null, null, null, null, null, -1, null)))
                .containsExactly("Bebês com assento deve ficar entre 0 e 8");
        assertThat(mensagens(comNumeros(null, null, null, null, null, 9, null)))
                .containsExactly("Bebês com assento deve ficar entre 0 e 8");
        assertThat(mensagens(comNumeros(null, null, null, null, null, null, -1)))
                .containsExactly("Bebês no colo deve ficar entre 0 e 8");
        assertThat(mensagens(comNumeros(null, null, null, null, null, null, 9)))
                .containsExactly("Bebês no colo deve ficar entre 0 e 8");
    }
}

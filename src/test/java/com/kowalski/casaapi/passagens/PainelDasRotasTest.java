package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.passagens.PassagensRepository.AlertaEnviado;
import com.kowalski.casaapi.passagens.PassagensRepository.PrecosDoTrecho;
import com.kowalski.casaapi.passagens.PassagensRepository.Robo;
import com.kowalski.casaapi.passagens.PassagensRepository.SomaDoTrecho;
import com.kowalski.casaapi.passagens.PassagensResponse.Alerta;
import com.kowalski.casaapi.passagens.PassagensResponse.Faixa;
import com.kowalski.casaapi.passagens.PassagensResponse.Ponto;
import com.kowalski.casaapi.passagens.PassagensResponse.Serie;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static com.kowalski.casaapi.passagens.RotasDeTeste.HOJE;
import static com.kowalski.casaapi.passagens.RotasDeTeste.NOME;
import static com.kowalski.casaapi.passagens.RotasDeTeste.comIdas;
import static com.kowalski.casaapi.passagens.RotasDeTeste.rota;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class PainelDasRotasTest {

    private static final OffsetDateTime AGORA = OffsetDateTime.parse("2026-12-24T12:00:00-03:00");
    private static final LocalDate IDA = HOJE.plusDays(10);
    private static final RotaConfigurada DOIS_DESTINOS =
            rota(true, List.of("AAA"), List.of("BBB", "CCC"), comIdas(IDA, HOJE.minusDays(2)).datas(), null);

    private static PainelDasRotas painel(double intervalo, RotaMonitorada... rotas) {
        return new PainelDasRotas(List.of(rotas), new Robo(AGORA, intervalo, "BRL"), HOJE, AGORA.toInstant());
    }

    private static RotaMonitorada monitorada(RotaConfigurada cfg, OffsetDateTime precosDesde, OffsetDateTime atualizadoEm) {
        return new RotaMonitorada(cfg, Map.of("id", 7, "nome", cfg.nome()), precosDesde, atualizadoEm);
    }

    private static RotaMonitorada monitorada(RotaConfigurada cfg) {
        return monitorada(cfg, null, AGORA.minusDays(60));
    }

    private static Trecho para(String destino, LocalDate ida) {
        return new Trecho(NOME, "AAA", destino, ida, null);
    }

    private static PrecosDoTrecho visto(Trecho trecho, int preco, OffsetDateTime em) {
        Ponto ponto = new Ponto(em, preco, "Cia Teste", 0);
        return new PrecosDoTrecho(trecho, "https://exemplo.test", ponto, ponto, preco, 1);
    }

    private static List<Serie> series(PrecosDoTrecho... precos) {
        return painel(6, monitorada(DOIS_DESTINOS)).series(List.of(precos), List.of(), Map.of());
    }

    private static SomaDoTrecho soma(Trecho trecho, long total, long buscas) {
        return new SomaDoTrecho(trecho, HOJE, 1, total, buscas);
    }

    private static SomaDoTrecho doDia(Trecho trecho, LocalDate dia, int menor) {
        return new SomaDoTrecho(trecho, dia, menor, 99_999, 9);
    }

    private static Object trintaDias(SomaDoTrecho... somas) {
        return painel(6, monitorada(DOIS_DESTINOS)).rotas(List.of(somas)).getFirst().get("trintaDias");
    }

    private static Serie comSomas(SomaDoTrecho... somas) {
        return painel(6, monitorada(DOIS_DESTINOS))
                .series(List.of(visto(para("BBB", IDA), 900, AGORA)), List.of(somas), Map.of()).getFirst();
    }

    @Test
    void oPrecoValeAteOLimiteExatoDaValidade() {
        assertThat(series(visto(para("BBB", IDA), 900, AGORA.minusHours(24))).getFirst().recente()).isTrue();
        assertThat(series(visto(para("BBB", IDA), 900, AGORA.minusHours(24).minusMinutes(1))).getFirst().recente()).isFalse();
    }

    @Test
    void trechoForaDaRotaAtualERotaRemovidaSomem() {
        Trecho removida = new Trecho("Removida", "AAA", "BBB", IDA, null);
        assertThat(series(visto(para("BBB", IDA), 900, AGORA), visto(para("DDD", IDA), 900, AGORA),
                visto(para("BBB", IDA.plusDays(1)), 900, AGORA), visto(removida, 900, AGORA)))
                .extracting(Serie::destino, Serie::ida).containsExactly(tuple("BBB", IDA));
    }

    @Test
    void mediaSaiAPartirDeDezBuscas() {
        Serie comNove = comSomas(soma(para("BBB", IDA), 9_000, 9));
        assertThat(comNove.media()).isNull();
        assertThat(comNove.buscasDaMedia()).isEqualTo(9);
        assertThat(comSomas(soma(para("BBB", IDA), 10_006, 10)).media()).isEqualTo(1001);
    }

    @Test
    void mediaJuntaAsDatasDaRotaDoMesmoParENaoMisturaAeroportosNemDatasDeFora() {
        Serie serie = comSomas(soma(para("BBB", IDA), 5_000, 5),
                soma(para("BBB", HOJE.minusDays(2)), 10_000, 5),
                soma(para("BBB", IDA.plusDays(1)), 90_000, 5),
                soma(para("CCC", IDA), 90_000, 5));
        assertThat(serie.media()).isEqualTo(1500);
        assertThat(serie.buscasDaMedia()).isEqualTo(10);
    }

    @Test
    void osPontosVaoParaOTrechoDeles() {
        Ponto ponto = new Ponto(AGORA, 800, "Cia Teste", 1);
        List<Serie> series = painel(6, monitorada(DOIS_DESTINOS)).series(
                List.of(visto(para("BBB", IDA), 900, AGORA), visto(para("CCC", IDA), 900, AGORA)), List.of(),
                Map.of(para("CCC", IDA), List.of(ponto)));
        assertThat(series).extracting(Serie::pontos).containsExactly(List.of(), List.of(ponto));
    }

    private static Integer precoAgora(OffsetDateTime precosDesde, int precoDeAgora, OffsetDateTime visto) {
        PainelDasRotas painel = painel(6, monitorada(DOIS_DESTINOS, precosDesde, AGORA));
        List<Serie> series = painel.series(List.of(visto(para("BBB", IDA), precoDeAgora, visto)), List.of(), Map.of());
        return painel.alertas(List.of(new AlertaEnviado(para("BBB", IDA), 900, AGORA.minusHours(5))), series).getFirst().precoAgora();
    }

    @Test
    void alertaValeEnquantoOPrecoDeAgoraForIgualOuMenor() {
        assertThat(precoAgora(null, 900, AGORA)).isEqualTo(900);
        assertThat(precoAgora(null, 850, AGORA)).isEqualTo(850);
        assertThat(precoAgora(null, 901, AGORA)).isNull();
        assertThat(precoAgora(null, 850, AGORA.minusDays(2))).isNull();
    }

    @Test
    void alertaDeAntesDoRecomecoNaoVale() {
        assertThat(precoAgora(AGORA.minusHours(5), 850, AGORA)).isEqualTo(850);
        assertThat(precoAgora(AGORA.minusHours(4), 850, AGORA)).isNull();
    }

    @Test
    void alertaDeRotaRemovidaContinuaNaListaSemPrecoDeAgora() {
        Trecho removida = new Trecho("Removida", "AAA", "BBB", IDA, null);
        List<Alerta> alertas = painel(6, monitorada(DOIS_DESTINOS)).alertas(List.of(new AlertaEnviado(removida, 900, AGORA)), List.of());
        assertThat(alertas).singleElement().satisfies(a -> {
            assertThat(a.rota()).isEqualTo("Removida");
            assertThat(a.precoAgora()).isNull();
        });
    }

    @Test
    void cadaRotaDizSeEstaVencidaSemPerderOQueJaTinha() {
        assertThat(painel(6, monitorada(comIdas(HOJE))).rotas(List.of()))
                .singleElement().satisfies(r -> assertThat(r).containsEntry("id", 7).containsEntry("nome", NOME)
                        .containsEntry("vencida", true).containsEntry("primeiraIda", null).containsEntry("trintaDias", null));
        assertThat(painel(6, monitorada(comIdas(IDA))).rotas(List.of()).getFirst()).containsEntry("vencida", false);
    }

    @Test
    void trintaDiasJuntaOMelhorPrecoDeCadaDiaEntreOsTrechosDaRota() {
        assertThat(trintaDias(
                doDia(para("BBB", IDA), HOJE, 900), doDia(para("CCC", IDA), HOJE, 700),
                doDia(para("BBB", IDA), HOJE.minusDays(1), 1000), doDia(para("CCC", IDA), HOJE.minusDays(1), 1400),
                doDia(para("BBB", IDA), HOJE.minusDays(2), 801))).isEqualTo(new Faixa(700, 1000, 834, 3));
    }

    @Test
    void trintaDiasIgnoraIdaQueJaPassouETrechoForaDaRota() {
        assertThat(trintaDias(doDia(para("BBB", IDA), HOJE, 900), doDia(para("BBB", HOJE.minusDays(2)), HOJE, 100),
                doDia(para("DDD", IDA), HOJE, 100), doDia(para("BBB", IDA.plusDays(1)), HOJE, 100)))
                .isEqualTo(new Faixa(900, 900, 900, 1));
        assertThat(trintaDias(doDia(para("BBB", HOJE.minusDays(2)), HOJE, 100))).isNull();
    }

    @Test
    void cadaRotaTemASuaFaixaEAIdaDeHojeNaoEntra() {
        RotaConfigurada outra = new RotaConfigurada("Outra", true, List.of("AAA"), List.of("BBB"), comIdas(HOJE, IDA).datas(), null,
                true, null, 1, 25, 1, 0, 0, 0);
        var rotas = painel(6, monitorada(DOIS_DESTINOS), monitorada(outra)).rotas(List.of(
                doDia(para("BBB", IDA), HOJE, 900), doDia(new Trecho("Outra", "AAA", "BBB", IDA, null), HOJE, 500),
                doDia(new Trecho("Outra", "AAA", "BBB", HOJE, null), HOJE, 100)));
        assertThat(rotas).extracting(r -> r.get("trintaDias")).containsExactly(new Faixa(900, 900, 900, 1), new Faixa(500, 500, 500, 1));
    }

    @Test
    void cadaRotaDizAPrimeiraIdaEPorQuantoTempoOPrecoVale() {
        assertThat(painel(6, monitorada(comIdas(IDA))).rotas(List.of()).getFirst())
                .containsEntry("primeiraIda", IDA).containsEntry("validadeMinutos", 1440L);
        assertThat(painel(18.5, monitorada(comIdas(IDA))).rotas(List.of()).getFirst()).containsEntry("validadeMinutos", 2220L);
    }

    @Test
    void semPrecoNovoAvisaDepoisDe24HorasOuDeQuatroIntervalos() {
        RotaMonitorada rota = monitorada(comIdas(IDA));
        assertThat(painel(1, rota).semPrecoDesde(AGORA.minusHours(24))).isEmpty();
        assertThat(painel(1, rota).semPrecoDesde(AGORA.minusHours(25))).contains(AGORA.minusHours(25));
        assertThat(painel(12, rota).semPrecoDesde(AGORA.minusHours(48))).isEmpty();
        assertThat(painel(12, rota).semPrecoDesde(AGORA.minusHours(49))).contains(AGORA.minusHours(49));
    }

    @Test
    void semNenhumPrecoContaDesdeARotaMaisAntiga() {
        assertThat(painel(6, monitorada(comIdas(IDA), null, AGORA.minusDays(3))).semPrecoDesde(null)).contains(AGORA.minusDays(3));
    }

    @Test
    void rotaPausadaVencidaOuMexidaHaPoucoNaoContaParaOAviso() {
        OffsetDateTime haUmaSemana = AGORA.minusDays(7);
        RotaConfigurada pausada = rota(false, List.of("AAA"), List.of("BBB"), comIdas(IDA).datas(), null);
        assertThat(painel(6, monitorada(pausada)).semPrecoDesde(haUmaSemana)).isEmpty();
        assertThat(painel(6, monitorada(comIdas(HOJE))).semPrecoDesde(haUmaSemana)).isEmpty();
        assertThat(painel(6, monitorada(comIdas(IDA), null, AGORA.minus(Duration.ofHours(24)))).semPrecoDesde(haUmaSemana)).isEmpty();
        assertThat(painel(6).semPrecoDesde(haUmaSemana)).isEmpty();
    }
}

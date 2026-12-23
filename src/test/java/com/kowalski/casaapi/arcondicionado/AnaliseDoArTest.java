package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Alerta;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Aparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.DiaDoAparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Nivel;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Periodo;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Ponto;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.TipoAlerta;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnaliseDoArTest {

    private static final String QUARTO = "climate.ar_condicionado_quarto";
    private static final String SALA = "climate.ar_condicionado";
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 14, 15, 0);

    private static Minuto minuto(String aparelho, String nome, LocalDateTime em, String modo, Double ajustado,
                                 Double ambiente, Double filtro) {
        return new Minuto(em, em.plusSeconds(10), new Leitura(aparelho, nome, modo, ajustado, ambiente, filtro, null));
    }

    private static Minuto quarto(int minutosAtras, String modo, Double ajustado, Double ambiente) {
        return minuto(QUARTO, "Quarto", AGORA.minusMinutes(minutosAtras), modo, ajustado, ambiente, 50.0);
    }

    private static List<Minuto> quartoSeguido(int deMinutosAtras, int ateMinutosAtras, String modo, double ajustado,
                                              double ambiente) {
        List<Minuto> r = new ArrayList<>();
        for (int m = deMinutosAtras; m >= ateMinutosAtras; m--) r.add(quarto(m, modo, ajustado, ambiente));
        return r;
    }

    private static Aparelho aparelho(String modo, Double ajustado, Double ambiente, Double filtro, boolean desatualizado,
                                     long minutosNoMaximo) {
        return new Aparelho(QUARTO, "Quarto", modo, Esforco.ligado(modo), ajustado, ambiente, filtro,
                Esforco.de(modo, ajustado, ambiente), AGORA, desatualizado, AGORA.minusHours(1), false, 60, minutosNoMaximo, 0, null, null, null, null,
                null, null, null);
    }

    private static List<Alerta> alertasDoQuarto(List<Minuto> minutos, LocalDateTime agora) {
        return AnaliseDoAr.alertas(AnaliseDoAr.aparelhos(minutos, agora), agora);
    }

    private static List<Minuto> quedaDe(int minutos, String modo) {
        List<Minuto> r = new ArrayList<>(quartoSeguido(60, minutos, "cool", 24, 24));
        for (int m = minutos - 1; m >= 0; m--) r.add(quarto(m, modo, null, null));
        return r;
    }

    @Nested
    class Aparelhos {

        @Test
        void semLeiturasNaoTemAparelhos() {
            assertThat(AnaliseDoAr.aparelhos(List.of(), AGORA)).isEmpty();
        }

        @Test
        void usaAUltimaLeituraDeCadaAparelhoEmOrdemDeNome() {
            List<Minuto> m = List.of(
                    minuto(SALA, "Sala", AGORA.minusMinutes(2), "off", 24.0, 27.0, 80.0),
                    quarto(2, "cool", 23.0, 25.5),
                    minuto(SALA, "Sala", AGORA.minusMinutes(1), "cool", 24.0, 26.0, 80.0),
                    quarto(1, "cool", 23.0, 25.0));

            List<Aparelho> r = AnaliseDoAr.aparelhos(m, AGORA);

            assertThat(r).extracting(Aparelho::nome).containsExactly("Quarto", "Sala");
            Aparelho q = r.getFirst();
            assertThat(q.aparelho()).isEqualTo(QUARTO);
            assertThat(q.modo()).isEqualTo("cool");
            assertThat(q.ligado()).isTrue();
            assertThat(q.ajustado()).isEqualTo(23.0);
            assertThat(q.ambiente()).isEqualTo(25.0);
            assertThat(q.filtro()).isEqualTo(50.0);
            assertThat(q.esforco()).isEqualTo(Esforco.MAXIMO);
            assertThat(q.recebidoEm()).isEqualTo(AGORA.minusMinutes(1).plusSeconds(10));
            assertThat(r.getLast().esforco()).isEqualTo(Esforco.MAXIMO);
        }

        @Test
        void potenciaEAUltimaEKwhHojeSomaOsMinutosDeHoje() {
            LocalDateTime meiaNoite = AGORA.toLocalDate().atStartOfDay();
            List<Minuto> m = new ArrayList<>();
            m.add(new Minuto(meiaNoite.minusMinutes(1), meiaNoite, new Leitura(QUARTO, "Quarto", "cool", 23.0, 25.0, 50.0, 6000.0)));
            for (int i = 0; i < 60; i++) {
                LocalDateTime em = meiaNoite.plusMinutes(i);
                m.add(new Minuto(em, em, new Leitura(QUARTO, "Quarto", "cool", 23.0, 25.0, 50.0, i == 59 ? 600.0 : 1000.0)));
            }

            Aparelho a = AnaliseDoAr.aparelhos(m, meiaNoite.plusMinutes(60)).getFirst();

            assertThat(a.potencia()).isEqualTo(600.0);
            assertThat(a.kwhHoje()).isEqualTo(0.99);
        }

        @Test
        void arQueNaoMedePotenciaFicaSemConsumo() {
            Aparelho a = AnaliseDoAr.aparelhos(quartoSeguido(5, 0, "cool", 23, 25), AGORA).getFirst();

            assertThat(a.potencia()).isNull();
            assertThat(a.kwhHoje()).isNull();
        }

        @Test
        void semNomeUsaOEntityId() {
            List<Aparelho> r = AnaliseDoAr.aparelhos(
                    List.of(minuto(SALA, null, AGORA.minusMinutes(1), "off", null, null, null)), AGORA);
            assertThat(r.getFirst().nome()).isEqualTo(SALA);
        }

        @Test
        void leituraComMaisDeTresMinutosFicaDesatualizada() {
            Minuto tresMinutos = new Minuto(AGORA.minusMinutes(3), AGORA.minusMinutes(3),
                    new Leitura(QUARTO, "Quarto", "cool", 23.0, 23.0, 50.0, null));
            Minuto tresEUmSegundo = new Minuto(AGORA.minusMinutes(4), AGORA.minusMinutes(3).minusSeconds(1),
                    new Leitura(SALA, "Sala", "cool", 23.0, 23.0, 50.0, null));

            List<Aparelho> r = AnaliseDoAr.aparelhos(List.of(tresEUmSegundo, tresMinutos), AGORA);

            assertThat(r).extracting(Aparelho::nome, Aparelho::desatualizado)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("Quarto", false),
                            org.assertj.core.groups.Tuple.tuple("Sala", true));
        }

        @Test
        void desdeEOInicioDoEstadoAtualMesmoComModoDiferente() {
            List<Minuto> m = new ArrayList<>(quartoSeguido(30, 21, "off", 23, 27));
            m.addAll(quartoSeguido(20, 11, "dry", 23, 26));
            m.addAll(quartoSeguido(10, 0, "cool", 23, 25));

            assertThat(AnaliseDoAr.aparelhos(m, AGORA).getFirst().desde()).isEqualTo(AGORA.minusMinutes(20));
        }

        @Test
        void desdeDeQuemSempreEsteveAssimEOPrimeiroMinutoGravado() {
            assertThat(AnaliseDoAr.aparelhos(quartoSeguido(5, 0, "off", 23, 27), AGORA).getFirst().desde())
                    .isEqualTo(AGORA.minusMinutes(5));
        }

        @Test
        void desdeAntesDizQuandoOEstadoJaVinhaDeAntesDasLeituras() {
            List<Minuto> mudou = new ArrayList<>(quartoSeguido(30, 21, "off", 23, 27));
            mudou.addAll(quartoSeguido(20, 0, "cool", 23, 25));

            assertThat(AnaliseDoAr.aparelhos(mudou, AGORA).getFirst().desdeAntes()).isFalse();
            assertThat(AnaliseDoAr.aparelhos(quartoSeguido(5, 0, "cool", 23, 27), AGORA).getFirst().desdeAntes()).isTrue();
        }

        @Test
        void leiturasQueComecamSemConexaoNaoSabemQuandoOEstadoComecou() {
            List<Minuto> m = new ArrayList<>(List.of(quarto(11, "unavailable", null, null)));
            m.addAll(quartoSeguido(10, 0, "cool", 23, 25));

            Aparelho a = AnaliseDoAr.aparelhos(m, AGORA).getFirst();

            assertThat(a.desde()).isEqualTo(AGORA.minusMinutes(10));
            assertThat(a.desdeAntes()).isTrue();
        }

        @Test
        void quedaDeConexaoNaoZeraODesde() {
            List<Minuto> m = new ArrayList<>(quartoSeguido(40, 31, "off", 23, 27));
            m.addAll(quartoSeguido(30, 11, "cool", 23, 25));
            m.add(quarto(10, "unavailable", null, null));
            m.add(quarto(9, "unknown", null, null));
            m.addAll(quartoSeguido(8, 0, "cool", 23, 25));

            Aparelho a = AnaliseDoAr.aparelhos(m, AGORA).getFirst();

            assertThat(a.desde()).isEqualTo(AGORA.minusMinutes(30));
            assertThat(a.minutosSemConexao()).isZero();
        }

        @Test
        void semConexaoAgoraODesdeEOInicioDaQueda() {
            Aparelho a = AnaliseDoAr.aparelhos(quedaDe(12, "unavailable"), AGORA).getFirst();

            assertThat(a.desde()).isEqualTo(AGORA.minusMinutes(11));
            assertThat(a.minutosSemConexao()).isEqualTo(12);
            assertThat(a.desdeAntes()).isFalse();
        }

        @Test
        void minutosLigadoHojeNaoContaOntem() {
            List<Minuto> m = new ArrayList<>();
            LocalDateTime meiaNoite = AGORA.toLocalDate().atStartOfDay();
            for (int i = 1; i <= 5; i++) m.add(minuto(QUARTO, "Quarto", meiaNoite.minusMinutes(i), "cool", 23.0, 24.0, 50.0));
            for (int i = 0; i < 7; i++) m.add(minuto(QUARTO, "Quarto", meiaNoite.plusMinutes(i), "cool", 23.0, 24.0, 50.0));
            m.add(minuto(QUARTO, "Quarto", meiaNoite.plusMinutes(7), "off", 23.0, 24.0, 50.0));

            assertThat(AnaliseDoAr.aparelhos(m.stream().sorted(java.util.Comparator.comparing(Minuto::em)).toList(), AGORA)
                    .getFirst().minutosLigadoHoje()).isEqualTo(7);
        }

        @Test
        void minutosNoMaximoContaSoASequenciaFinal() {
            List<Minuto> m = new ArrayList<>(quartoSeguido(100, 81, "cool", 23, 25));
            m.addAll(quartoSeguido(80, 71, "cool", 23, 23.2));
            m.addAll(quartoSeguido(70, 0, "cool", 23, 25));

            assertThat(AnaliseDoAr.aparelhos(m, AGORA).getFirst().minutosNoMaximo()).isEqualTo(71);
        }

        @Test
        void foraDoMaximoAgoraEZero() {
            List<Minuto> m = new ArrayList<>(quartoSeguido(100, 1, "cool", 23, 25));
            m.add(quarto(0, "cool", 23.0, 23.6));

            assertThat(AnaliseDoAr.aparelhos(m, AGORA).getFirst().minutosNoMaximo()).isZero();
        }

        @Test
        void faltaCurtaDeLeituraNaoQuebraOMaximoMasFaltaLongaSim() {
            List<Minuto> curta = new ArrayList<>(quartoSeguido(20, 10, "cool", 23, 25));
            curta.addAll(quartoSeguido(7, 0, "cool", 23, 25));
            assertThat(AnaliseDoAr.aparelhos(curta, AGORA).getFirst().minutosNoMaximo()).isEqualTo(21);

            List<Minuto> longa = new ArrayList<>(quartoSeguido(20, 10, "cool", 23, 25));
            longa.addAll(quartoSeguido(5, 0, "cool", 23, 25));
            assertThat(AnaliseDoAr.aparelhos(longa, AGORA).getFirst().minutosNoMaximo()).isEqualTo(6);
        }
    }

    @Nested
    class Alertas {

        @Test
        void compressorNoMaximoHaUmaHoraEAlertaCritico() {
            List<Alerta> r = AnaliseDoAr.alertas(List.of(aparelho("cool", 23.0, 25.0, 50.0, false, 160)), AGORA);

            assertThat(r).hasSize(2);
            Alerta a = r.getFirst();
            assertThat(a.tipo()).isEqualTo(TipoAlerta.COMPRESSOR_NO_MAXIMO);
            assertThat(a.nivel()).isEqualTo(Nivel.CRITICO);
            assertThat(a.titulo()).isEqualTo("Quarto: compressor no máximo há 2h40");
            assertThat(a.detalhe()).contains("25,0 °C", "23,0 °C", "ajustado perto de 25 °C");
            assertThat(a.desde()).isEqualTo(AGORA.minusMinutes(160));
        }

        @Test
        void noMaximoPelaPotenciaSemTemperaturaAmbienteAlertaSemSugerirGraus() {
            Alerta a = AnaliseDoAr.alertas(List.of(aparelho("cool", 24.0, null, null, false, 90)), AGORA).getFirst();

            assertThat(a.tipo()).isEqualTo(TipoAlerta.COMPRESSOR_NO_MAXIMO);
            assertThat(a.detalhe()).isEqualTo(
                    "Ambiente sem leitura e ajustado em 24,0 °C. Suba o ajustado um pouco para aliviar o compressor e o consumo.");
        }

        @Test
        void noMaximoSemAjustadoNaoMostraValorVazio() {
            Alerta a = AnaliseDoAr.alertas(List.of(aparelho("cool", null, 26.0, null, false, 90)), AGORA).getFirst();

            assertThat(a.detalhe()).isEqualTo(
                    "Ambiente em 26,0 °C e ajustado sem leitura. Deixe o ajustado perto de 26 °C para aliviar o compressor e o consumo.");
        }

        @Test
        void menosDeUmaHoraNoMaximoNaoAlerta() {
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("cool", 24.0, 25.5, 50.0, false, 59)), AGORA)).isEmpty();
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("cool", 24.0, 25.5, 50.0, false, 60)), AGORA))
                    .extracting(Alerta::tipo).containsExactly(TipoAlerta.COMPRESSOR_NO_MAXIMO);
        }

        @Test
        void ajusteAbaixoDe24ResfriandoEAviso() {
            List<Alerta> r = AnaliseDoAr.alertas(List.of(aparelho("cool", 23.0, 23.0, 50.0, false, 0)), AGORA);

            assertThat(r).extracting(Alerta::tipo, Alerta::nivel)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple(TipoAlerta.AJUSTE_BAIXO, Nivel.AVISO));
            assertThat(r.getFirst().titulo()).isEqualTo("Quarto: ajustado em 23,0 °C");
        }

        @Test
        void ajusteBaixoNoModoDesumidificarTambemAvisa() {
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("dry", 22.0, 22.0, 50.0, false, 0)), AGORA))
                    .extracting(Alerta::tipo).containsExactly(TipoAlerta.AJUSTE_BAIXO);
        }

        @Test
        void ajusteDe24OuDesligadoNaoAvisa() {
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("cool", 24.0, 24.0, 50.0, false, 0)), AGORA)).isEmpty();
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("off", 20.0, 27.0, 50.0, false, 0)), AGORA)).isEmpty();
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("heat", 20.0, 19.0, 50.0, false, 0)), AGORA)).isEmpty();
        }

        @Test
        void filtroBaixoNaoGeraAlerta() {
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("off", 24.0, 24.0, 0.0, false, 0)), AGORA)).isEmpty();
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("off", 24.0, 24.0, 10.0, false, 0)), AGORA)).isEmpty();
        }

        @Test
        void semLeituraRecenteSoAvisaQueParouDeChegar() {
            List<Alerta> r = AnaliseDoAr.alertas(List.of(aparelho("cool", 22.0, 26.0, 5.0, true, 120)), AGORA);

            assertThat(r).extracting(Alerta::tipo).containsExactly(TipoAlerta.SEM_LEITURA);
            assertThat(r.getFirst().nivel()).isEqualTo(Nivel.AVISO);
            assertThat(r.getFirst().desde()).isEqualTo(AGORA);
        }

        @Test
        void quinzeMinutosSemConexaoAvisa() {
            List<Alerta> r = alertasDoQuarto(quedaDe(15, "unavailable"), AGORA);

            assertThat(r).containsExactly(new Alerta(QUARTO, "Quarto", Nivel.AVISO, TipoAlerta.SEM_CONEXAO,
                    "Quarto: sem conexão há 15 min", "Confira se o ar está na tomada e no Wi-Fi.", AGORA.minusMinutes(14)));
        }

        @Test
        void estadoDesconhecidoTambemContaComoSemConexao() {
            assertThat(alertasDoQuarto(quedaDe(20, "unknown"), AGORA))
                    .extracting(Alerta::tipo).containsExactly(TipoAlerta.SEM_CONEXAO);
        }

        @Test
        void quedaDeCatorzeMinutosNaoAvisa() {
            assertThat(alertasDoQuarto(quedaDe(14, "unavailable"), AGORA)).isEmpty();
        }

        @Test
        void faltaLongaDeLeiturasDuranteAQuedaRecomecaAContagem() {
            List<Minuto> m = new ArrayList<>(List.of(quarto(480, "unavailable", null, null)));
            for (int i = 4; i >= 0; i--) m.add(quarto(i, "unavailable", null, null));

            Aparelho a = AnaliseDoAr.aparelhos(m, AGORA).getFirst();

            assertThat(a.minutosSemConexao()).isEqualTo(5);
            assertThat(a.desde()).isEqualTo(AGORA.minusMinutes(4));
            assertThat(alertasDoQuarto(m, AGORA)).isEmpty();
        }

        @Test
        void faltaCurtaDeLeiturasDuranteAQuedaNaoZeraAContagem() {
            List<Minuto> m = quedaDe(20, "unavailable");
            m.removeIf(x -> x.em().equals(AGORA.minusMinutes(9)) || x.em().equals(AGORA.minusMinutes(8)));

            assertThat(alertasDoQuarto(m, AGORA)).extracting(Alerta::titulo)
                    .containsExactly("Quarto: sem conexão há 20 min");
        }

        @Test
        void tresMinutosSemLeituraDuranteAQuedaJaRecomecamAContagem() {
            List<Minuto> m = quedaDe(20, "unavailable");
            m.removeIf(x -> x.em().isAfter(AGORA.minusMinutes(10)) && x.em().isBefore(AGORA.minusMinutes(6)));

            assertThat(AnaliseDoAr.aparelhos(m, AGORA).getFirst().minutosSemConexao()).isEqualTo(7);
        }

        @Test
        void semConexaoEDepoisSemLeituraSoAvisaQueParouDeChegar() {
            assertThat(alertasDoQuarto(quedaDe(20, "unavailable"), AGORA.plusMinutes(10)))
                    .extracting(Alerta::tipo).containsExactly(TipoAlerta.SEM_LEITURA);
        }

        private static Aparelho ligadoHa(int minutos, Programacao programacao) {
            return AnaliseDoAr.aparelhos(quartoSeguido(minutos, 0, "cool", 24, 24), AGORA).getFirst()
                    .comProgramacao(programacao);
        }

        private static Programacao limiteDe4Horas() {
            return new Programacao(QUARTO, null, null, false, 4);
        }

        @Test
        void ligadoAteOLimiteExatoAvisaEUmMinutoAntesNao() {
            assertThat(AnaliseDoAr.alertas(List.of(ligadoHa(239, limiteDe4Horas())), AGORA)).isEmpty();
            assertThat(AnaliseDoAr.alertas(List.of(ligadoHa(240, limiteDe4Horas())), AGORA)).containsExactly(
                    new Alerta(QUARTO, "Quarto", Nivel.AVISO, TipoAlerta.LIGADO_DEMAIS, "Quarto: ligado há 4h00",
                            "Passou do limite de 4 h escolhido para este ar.", AGORA.minusMinutes(240)));
        }

        @Test
        void semLimiteOuComDesligamentoProgramadoNaoAvisaLigadoDemais() {
            Programacao semLimite = new Programacao(QUARTO, null, null, false, null);
            Programacao vaiDesligar = new Programacao(QUARTO, AGORA.plusHours(1), null, false, 4);

            assertThat(AnaliseDoAr.alertas(List.of(ligadoHa(1000, semLimite)), AGORA)).isEmpty();
            assertThat(AnaliseDoAr.alertas(List.of(ligadoHa(1000, vaiDesligar)), AGORA)).isEmpty();
        }

        @Test
        void desligadoHaMuitoTempoNaoAvisaLigadoDemais() {
            Aparelho desligado = AnaliseDoAr.aparelhos(quartoSeguido(600, 0, "off", 24, 24), AGORA).getFirst()
                    .comProgramacao(limiteDe4Horas());

            assertThat(AnaliseDoAr.alertas(List.of(desligado), AGORA)).isEmpty();
        }

        @Test
        void quedaCurtaNaoZeraAContagemDeLigadoDemais() {
            List<Minuto> m = new ArrayList<>(quartoSeguido(300, 100, "cool", 24, 24));
            for (int i = 99; i >= 90; i--) m.add(quarto(i, "unavailable", null, null));
            m.addAll(quartoSeguido(89, 0, "cool", 24, 24));
            Aparelho a = AnaliseDoAr.aparelhos(m, AGORA).getFirst().comProgramacao(limiteDe4Horas());

            assertThat(AnaliseDoAr.alertas(List.of(a), AGORA)).extracting(Alerta::titulo)
                    .containsExactly("Quarto: ligado há 5h00");
        }

        @Test
        void naoDesligouNaHoraEUrgenteEApareceMesmoSemLeituraOuSemConexao() {
            Programacao falhou = new Programacao(QUARTO, AGORA.minusMinutes(20), AGORA.minusMinutes(20), true, null);
            Alerta esperado = new Alerta(QUARTO, "Quarto", Nivel.CRITICO, TipoAlerta.NAO_DESLIGOU,
                    "Quarto: não desligou às 14:40", "Confira o aparelho ou desligue pela tela.", AGORA.minusMinutes(20));

            assertThat(AnaliseDoAr.alertas(List.of(ligadoHa(60, falhou)), AGORA)).containsExactly(esperado);
            assertThat(AnaliseDoAr.alertas(List.of(AnaliseDoAr.aparelhos(quedaDe(5, "unavailable"), AGORA).getFirst()
                    .comProgramacao(falhou)), AGORA)).containsExactly(esperado);
            assertThat(AnaliseDoAr.alertas(List.of(aparelho("cool", 24.0, 24.0, null, true, 0).comProgramacao(falhou)), AGORA))
                    .extracting(Alerta::tipo).containsExactly(TipoAlerta.NAO_DESLIGOU, TipoAlerta.SEM_LEITURA);
        }

        @Test
        void naoDesligouSomeQuandoOArAparecDesligado() {
            Programacao falhou = new Programacao(QUARTO, AGORA.minusMinutes(20), AGORA.minusMinutes(20), true, null);

            assertThat(AnaliseDoAr.alertas(List.of(aparelho("off", 24.0, 24.0, null, false, 0).comProgramacao(falhou)), AGORA))
                    .isEmpty();
        }

        @Test
        void maisGravesVemPrimeiro() {
            List<Alerta> r = AnaliseDoAr.alertas(List.of(aparelho("cool", 23.0, 25.0, 5.0, false, 90)), AGORA);

            assertThat(r).extracting(Alerta::nivel).containsExactly(Nivel.CRITICO, Nivel.AVISO);
        }
    }

    @Nested
    class Dia {

        private static final LocalDate HOJE = AGORA.toLocalDate();

        @Test
        void juntaMinutosNoMaximoEmPeriodosComFolgaCurta() {
            List<Minuto> m = new ArrayList<>(quartoSeguido(30, 26, "cool", 23, 23));
            m.addAll(quartoSeguido(25, 21, "cool", 23, 25));
            m.addAll(quartoSeguido(18, 16, "cool", 23, 25));
            m.addAll(quartoSeguido(15, 11, "cool", 23, 23));
            m.addAll(quartoSeguido(2, 0, "cool", 23, 25));

            List<Periodo> p = AnaliseDoAr.periodosNoMaximo(m);

            assertThat(p).containsExactly(
                    new Periodo(AGORA.minusMinutes(25), AGORA.minusMinutes(15), 8),
                    new Periodo(AGORA.minusMinutes(2), AGORA.plusMinutes(1), 3));
        }

        @Test
        void semMinutosNoMaximoNaoTemPeriodos() {
            assertThat(AnaliseDoAr.periodosNoMaximo(quartoSeguido(10, 0, "off", 23, 27))).isEmpty();
        }

        @Test
        void resumeOsMinutosDoDia() {
            List<Minuto> m = new ArrayList<>(quartoSeguido(10, 7, "off", 20, 27));
            m.addAll(quartoSeguido(6, 4, "cool", 24, 25.6));
            m.addAll(quartoSeguido(3, 1, "cool", 23, 24));
            m.add(quarto(0, "unavailable", null, null));

            DiaDoAparelho d = AnaliseDoAr.dia(HOJE, m).orElseThrow();

            assertThat(d.resumo()).isEqualTo(new ArCondicionadoDtos.ResumoDia(HOJE, QUARTO, "Quarto", 6, 3, 11, 23.0, 27.0, null, 7));
            assertThat(d.noMaximo()).containsExactly(new Periodo(AGORA.minusMinutes(6), AGORA.minusMinutes(3), 3));
            assertThat(d.pontos()).hasSize(11);
            assertThat(d.pontos().getFirst()).isEqualTo(new Ponto("14:50", 0, 20.0, 27.0, Esforco.DESLIGADO, null));
            assertThat(d.pontos().get(4)).isEqualTo(new Ponto("14:54", 1, 24.0, 25.6, Esforco.MAXIMO, null));
            assertThat(d.pontos().getLast()).isEqualTo(new Ponto("15:00", null, null, null, Esforco.SEM_DADOS, null));
        }

        @Test
        void diaSomaOConsumoEOPontoTrazAPotencia() {
            List<Minuto> m = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                LocalDateTime em = HOJE.atTime(14, i);
                m.add(new Minuto(em, em, new Leitura(QUARTO, "Quarto", "cool", 23.0, 25.0, null, i < 10 ? null : 1200.0)));
            }

            DiaDoAparelho d = AnaliseDoAr.dia(HOJE, m).orElseThrow();

            assertThat(d.resumo().kwh()).isEqualTo(0.4);
            assertThat(d.resumo().minutosSemPotencia()).isEqualTo(10);
            assertThat(d.pontos().getFirst().potencia()).isNull();
            assertThat(d.pontos().getLast().potencia()).isEqualTo(1200.0);
        }

        @Test
        void pontoComModoDesconhecidoFicaSemValorDeLigado() {
            DiaDoAparelho d = AnaliseDoAr.dia(HOJE, List.of(quarto(0, "unknown", 23.0, 25.0))).orElseThrow();

            assertThat(d.pontos()).containsExactly(new Ponto("15:00", null, 23.0, 25.0, Esforco.SEM_DADOS, null));
        }

        @Test
        void semMinutosNoDiaNaoHaResumo() {
            assertThat(AnaliseDoAr.dia(HOJE, List.of())).isEmpty();
        }
    }

    @Nested
    class Referencia {

        @Test
        void historicoCom10HorasLigadoVenceAEtiqueta() {
            assertThat(AnaliseDoAr.referencia(1600.0, 600, 1200.0)).isEqualTo(1600.0);
        }

        @Test
        void historicoCurtoUsaAEtiqueta() {
            assertThat(AnaliseDoAr.referencia(1600.0, 599, 1200.0)).isEqualTo(1200.0);
            assertThat(AnaliseDoAr.referencia(null, 0, 1200.0)).isEqualTo(1200.0);
        }

        @Test
        void semHistoricoNemEtiquetaFicaSemReferencia() {
            assertThat(AnaliseDoAr.referencia(1600.0, 599, null)).isNull();
            assertThat(AnaliseDoAr.referencia(null, 0, null)).isNull();
        }
    }
}

package com.kowalski.casaapi.crescimento;

import com.kowalski.casaapi.crescimento.consulta.ConsultaMarcada;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.crianca.Sexo;
import com.kowalski.casaapi.crescimento.medida.AvaliacaoCrescimento;
import com.kowalski.casaapi.crescimento.medida.Medicao;
import com.kowalski.casaapi.crescimento.medida.MedidaDtos.*;
import com.kowalski.casaapi.crescimento.oms.Indicador;
import com.kowalski.casaapi.crescimento.oms.TabelaOms;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;

class AvaliacaoCrescimentoTest {

    static final TabelaOms OMS = TabelaOmsTest.OMS;
    final AvaliacaoCrescimento avaliacao = new AvaliacaoCrescimento(OMS);
    static final LocalDate NASC = LocalDate.of(2026, 1, 1);

    static Crianca crianca(Double ig) {
        Crianca c = nova(Crianca.class);
        com(c, "id", UUID.randomUUID());
        com(c, "nome", "Teste");
        com(c, "nascimento", NASC);
        com(c, "sexo", Sexo.M);
        com(c, "idadeGestacionalSemanas", ig);
        com(c, "pesoNascerKg", 3.3);
        return c;
    }

    static Medicao peso(int dias, double kg) {
        Medicao m = nova(Medicao.class);
        com(m, "id", UUID.randomUUID());
        com(m, "data", NASC.plusDays(dias));
        com(m, "pesoKg", kg);
        return m;
    }

    double pesoNoZ(int dias, double z) {
        return OMS.valor(Indicador.PESO, Sexo.M, dias, z);
    }

    List<String> codigos(ResumoResponse r) {
        return r.alertas().stream().map(Alerta::codigo).toList();
    }

    @Test
    void crescimentoNaMedianaNaoGeraAlertaDeAtencao() {
        List<Medicao> ms = new ArrayList<>();
        for (int d = 30; d <= 150; d += 30) ms.add(peso(d, pesoNoZ(d, 0)));
        ResumoResponse r = avaliacao.resumo(crianca(39.0), ms, NASC.plusDays(160));
        assertThat(r.alertas()).noneMatch(a -> a.nivel() == Nivel.ATENCAO);
        assertThat(r.ultimas().get(Indicador.PESO).faixa()).isEqualTo(Faixa.ESPERADA);
        assertThat(r.ganhoPeso().situacao()).isEqualTo("ESPERADO");
        assertThat(r.diasDesdeUltimaPesagem()).isEqualTo(10);
    }

    @Test
    void semDuasPesagensEmDiasDiferentesNaoHaGanhoDePeso() {
        ResumoResponse umaPesagem = avaliacao.resumo(crianca(39.0), List.of(peso(30, pesoNoZ(30, 0))), NASC.plusDays(40));
        ResumoResponse mesmoDia = avaliacao.resumo(crianca(39.0),
                List.of(peso(30, pesoNoZ(30, 0)), peso(30, pesoNoZ(30, 0.1))), NASC.plusDays(40));

        assertThat(umaPesagem.ganhoPeso()).isNull();
        assertThat(mesmoDia.ganhoPeso()).isNull();
    }

    @Test
    void quedaDeDuasLinhasDePercentil() {
        List<Medicao> ms = List.of(peso(60, pesoNoZ(60, 0.2)), peso(120, pesoNoZ(120, -1.5)));
        ResumoResponse r = avaliacao.resumo(crianca(39.0), ms, NASC.plusDays(125));
        assertThat(codigos(r)).contains("CRUZOU_LINHAS");
    }

    @Test
    void quedaDeDuasLinhasMostraAsDatasNoFormatoBrasileiro() {
        List<Medicao> ms = List.of(peso(60, pesoNoZ(60, 0.2)), peso(120, pesoNoZ(120, -1.5)));
        ResumoResponse r = avaliacao.resumo(crianca(39.0), ms, NASC.plusDays(125));

        Alerta cruzou = r.alertas().stream().filter(a -> a.codigo().equals("CRUZOU_LINHAS")).findFirst().orElseThrow();
        assertThat(cruzou.texto()).contains("entre 02/03/2026 e 01/05/2026").doesNotContain("2026-03-02");
    }

    @Test
    void foraDaFaixaEPesoQueCaiu() {
        List<Medicao> ms = List.of(peso(60, 5.0), peso(90, 4.6));
        ResumoResponse r = avaliacao.resumo(crianca(39.0), ms, NASC.plusDays(92));
        assertThat(codigos(r)).contains("FORA_DA_FAIXA", "PESO_CAIU");
        assertThat(r.alertas().get(0).nivel()).isEqualTo(Nivel.ATENCAO);
    }

    @Test
    void perdaDePesoNormalDaPrimeiraSemanaNaoAlerta() {
        List<Medicao> ms = List.of(peso(3, 3.15), peso(7, 3.1));
        ResumoResponse r = avaliacao.resumo(crianca(39.0), ms, NASC.plusDays(8));
        assertThat(codigos(r)).doesNotContain("PESO_CAIU");
    }

    @Test
    void semPesagemRecenteSugereRegistrar() {
        ResumoResponse r = avaliacao.resumo(crianca(39.0), List.of(peso(10, 3.6)), NASC.plusDays(80));
        assertThat(codigos(r)).containsExactly("PESAGEM_ATRASADA");
        assertThat(avaliacao.resumo(crianca(39.0), List.of(), NASC.plusDays(5)).alertas())
                .extracting(Alerta::titulo).containsExactly("Nenhuma pesagem registrada");
    }

    @Test
    void prematuroUsaIdadeCorrigida() {
        Crianca c = crianca(32.0);
        assertThat(Idade.correcao(c)).isEqualTo(56);
        assertThat(Idade.diasCurva(c, NASC.plusDays(100))).isEqualTo(44);
        assertThat(Idade.diasCurva(c, NASC.plusDays(800))).isEqualTo(800);
        assertThat(avaliacao.avaliar(c, Indicador.PESO, NASC.plusDays(10), 1.8).percentil()).isNull();
        MedidaAvaliada a = avaliacao.avaliar(c, Indicador.PESO, NASC.plusDays(100), pesoNoZ(44, 0));
        assertThat(a.percentil()).isBetween(49.0, 51.0);
    }

    @Test
    void curvaTrazAsLinhasEOPontoDoNascimento() {
        CurvaResponse curva = avaliacao.curva(crianca(39.0), Indicador.PESO, List.of(peso(60, 5.5)), NASC.plusDays(70));
        assertThat(curva.referencia().get(0).dias()).isZero();
        assertThat(curva.referencia().get(curva.referencia().size() - 1).dias()).isGreaterThanOrEqualTo(91);
        assertThat(curva.referencia()).allMatch(p -> p.p3() < p.p15() && p.p15() < p.p50() && p.p50() < p.p85() && p.p85() < p.p97());
        assertThat(curva.pontos()).hasSize(2);
        assertThat(curva.pontos().get(0).nascimento()).isTrue();
        assertThat(curva.idadeCorrigida()).isFalse();
    }

    @Test
    void idadePorExtenso() {
        assertThat(Idade.texto(NASC, NASC)).isEqualTo("0 dias");
        assertThat(Idade.texto(NASC, LocalDate.of(2026, 1, 13))).isEqualTo("12 dias");
        assertThat(Idade.texto(NASC, LocalDate.of(2026, 8, 4))).isEqualTo("7 meses e 3 dias");
        assertThat(Idade.texto(NASC, LocalDate.of(2027, 3, 1))).isEqualTo("1 ano e 2 meses");
        assertThat(Idade.texto(NASC, LocalDate.of(2027, 3, 2))).isEqualTo("1 ano, 2 meses e 1 dia");
    }

    static ConsultaMarcada consulta(LocalDate data, LocalTime hora) {
        ConsultaMarcada m = ConsultaMarcada.nova(UUID.randomUUID(), null, 7L, Instant.EPOCH);
        m.marcarPara(data, hora, null, Instant.EPOCH);
        return m;
    }

    @Test
    void resumoTrazAProximaConsultaEAMaisAntigaQuePassou() {
        LocalDate hoje = NASC.plusDays(100);

        ResumoResponse r = avaliacao.resumo(crianca(39.0), List.of(), hoje, List.of(consulta(hoje.minusDays(9), null),
                consulta(hoje.minusDays(2), null), consulta(hoje, LocalTime.of(14, 30)), consulta(hoje.plusDays(5), null)));

        assertThat(r.proximaConsulta()).isEqualTo(hoje);
        assertThat(r.horaDaProximaConsulta()).isEqualTo(LocalTime.of(14, 30));
        assertThat(r.consultaSemRegistro()).isEqualTo(hoje.minusDays(9));
    }

    @Test
    void resumoSemConsultaMarcadaNaoInventaData() {
        ResumoResponse r = avaliacao.resumo(crianca(39.0), List.of(), NASC.plusDays(100));

        assertThat(r.proximaConsulta()).isNull();
        assertThat(r.horaDaProximaConsulta()).isNull();
        assertThat(r.consultaSemRegistro()).isNull();
    }
}

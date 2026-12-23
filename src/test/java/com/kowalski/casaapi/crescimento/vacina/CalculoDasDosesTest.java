package com.kowalski.casaapi.crescimento.vacina;

import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.DoseResponse;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.SituacaoVacina;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;

import static com.kowalski.casaapi.crescimento.vacina.VacinaServiceTest.aplicada;
import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;

class CalculoDasDosesTest {

    static final LocalDate NASC = LocalDate.of(2026, 1, 10);
    static final String DOSE_ANTERIOR_60 = "60 dias depois da dose anterior";

    static DoseResponse dose(String id, LocalDate hoje, VacinaAplicada... aplicadas) {
        return new CalculoDasDoses(NASC, List.of(aplicadas), hoje).todas().stream()
                .filter(d -> d.id().equals(id)).findFirst().orElseThrow();
    }

    static VacinaAplicada extra(String nome, LocalDate data) {
        VacinaAplicada v = aplicada("extra-" + data, data);
        com(v, "nome", nome);
        com(v, "lote", "L1");
        return v;
    }

    @ParameterizedTest
    @CsvSource({"hepb,1", "bcg,60", "penta1,84", "penta3,84", "vip1,60", "vipR,60", "vipR2,60", "rota1,12", "rota2,24",
            "pneumo1,12", "pneumo2,12", "pneumoR,60", "menc1,12", "menc2,12", "acwy,60", "covid1,60", "covid3,60",
            "flu1,72", "flu7,72", "hepa,60", "dtp1,84", "dtp2,84", "vari2,84"})
    void cadaDoseValeAteAVesperaDaIdadeMaxima(String id, int meses) {
        LocalDate ultimoDia = NASC.plusMonths(meses).minusDays(1);

        assertThat(dose(id, ultimoDia).dataLimite()).isEqualTo(ultimoDia);
        assertThat(dose(id, ultimoDia).situacao()).isNotEqualTo(SituacaoVacina.PRAZO_ENCERRADO);
        assertThat(dose(id, ultimoDia.plusDays(1)).situacao()).isEqualTo(SituacaoVacina.PRAZO_ENCERRADO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"fa1", "faR", "scr1", "tetra"})
    void vacinaQueContinuaNaVidaAdultaNaoTemPrazo(String id) {
        assertThat(dose(id, NASC.plusYears(9)).dataLimite()).isNull();
        assertThat(dose(id, NASC.plusYears(9)).situacao()).isNotEqualTo(SituacaoVacina.PRAZO_ENCERRADO);
    }

    @Test
    void doseAplicadaContinuaAplicadaDepoisDoPrazo() {
        DoseResponse d = dose("rota1", NASC.plusYears(3), aplicada("rota1", NASC.plusMonths(2)));

        assertThat(d.situacao()).isEqualTo(SituacaoVacina.APLICADA);
        assertThat(d.aplicadaEm()).isEqualTo(NASC.plusMonths(2));
        assertThat(d.explicacao()).isNull();
        assertThat(d.aguardaAnterior()).isFalse();
    }

    @Test
    void segundoReforcoDaPolioEhAosQuatroAnos() {
        DoseResponse d = dose("vipR2", NASC.plusMonths(40), aplicada("vipR", NASC.plusMonths(15)));

        assertThat(d.vacina()).isEqualTo("VIP (poliomielite)");
        assertThat(d.dose()).isEqualTo("2º reforço");
        assertThat(d.dataPrevista()).isEqualTo(NASC.plusMonths(48));
        assertThat(d.situacao()).isEqualTo(SituacaoVacina.FUTURA);
    }

    @ParameterizedTest
    @CsvSource({"-31,FUTURA", "-30,PROXIMA", "-1,PROXIMA", "0,TOMAR_AGORA", "30,TOMAR_AGORA", "31,ATRASADA"})
    void situacaoPelosDiasAteAData(int dias, SituacaoVacina esperada) {
        assertThat(dose("fa1", NASC.plusMonths(9).plusDays(dias)).situacao()).isEqualTo(esperada);
    }

    @Test
    void anteriorTomadaNaIdadeCertaOuAntesNaoMudaAData() {
        for (LocalDate naData : List.of(NASC.plusMonths(2), NASC.plusMonths(2).minusDays(5))) {
            DoseResponse d = dose("penta2", NASC.plusMonths(3), aplicada("penta1", naData));

            assertThat(d.dataPrevista()).isEqualTo(NASC.plusMonths(4));
            assertThat(d.explicacao()).isNull();
        }
    }

    @Test
    void anteriorTomadaTardeEmpurraASeguintePeloIntervalo() {
        LocalDate tarde = NASC.plusMonths(3).plusDays(20);

        DoseResponse d = dose("penta2", tarde.plusDays(10), aplicada("penta1", tarde));

        assertThat(d.dataPrevista()).isEqualTo(tarde.plusDays(60));
        assertThat(d.explicacao()).isEqualTo(DOSE_ANTERIOR_60);
        assertThat(d.aguardaAnterior()).isFalse();
        assertThat(d.situacao()).isEqualTo(SituacaoVacina.FUTURA);
    }

    @Test
    void anteriorTardeQueCabeNoIntervaloMantemAIdade() {
        LocalDate umPoucoTarde = NASC.plusMonths(6).plusDays(20);

        DoseResponse d = dose("dtp1", umPoucoTarde.plusDays(1), aplicada("penta3", umPoucoTarde));

        assertThat(d.dataPrevista()).isEqualTo(NASC.plusMonths(15));
        assertThat(d.explicacao()).isNull();
    }

    @Test
    void doseEmpurradaEmpurraTambemADeDepois() {
        LocalDate tarde = NASC.plusMonths(5);
        VacinaAplicada primeira = aplicada("penta1", tarde);

        assertThat(dose("penta2", tarde, primeira).dataPrevista()).isEqualTo(tarde.plusDays(60));
        assertThat(dose("penta3", tarde, primeira).dataPrevista()).isEqualTo(tarde.plusDays(120));
        assertThat(dose("penta3", tarde, primeira).explicacao()).isEqualTo(DOSE_ANTERIOR_60);
    }

    @ParameterizedTest
    @CsvSource({"rota2,rota1,60 dias", "vip3,vip2,60 dias", "pneumoR,pneumo2,60 dias", "acwy,menc2,60 dias", "covid2,covid1,28 dias",
            "covid3,covid2,56 dias", "flu2,flu1,30 dias", "tetra,scr1,30 dias", "faR,fa1,30 dias", "vipR,vip3,6 meses",
            "vipR2,vipR,6 meses", "dtp1,penta3,6 meses", "dtp2,dtp1,6 meses", "vari2,tetra,3 meses", "flu3,flu2,12 meses",
            "flu4,flu3,12 meses"})
    void intervaloDeCadaDose(String id, String anterior, String intervalo) {
        int meses = CatalogoVacinas.dose(id).orElseThrow().meses();
        LocalDate naIdadeDaSeguinte = NASC.plusMonths(meses);

        DoseResponse d = dose(id, naIdadeDaSeguinte, aplicada(anterior, naIdadeDaSeguinte));

        assertThat(d.explicacao()).isEqualTo(intervalo + " depois da dose anterior");
        String[] partes = intervalo.split(" ");
        int quantidade = Integer.parseInt(partes[0]);
        assertThat(d.dataPrevista()).isEqualTo(partes[1].equals("dias") ? naIdadeDaSeguinte.plusDays(quantidade)
                : naIdadeDaSeguinte.plusMonths(quantidade));
    }

    @Test
    void anteriorVencidaSemRegistroDeixaASeguinteEsperando() {
        DoseResponse d = dose("penta2", NASC.plusMonths(5));

        assertThat(d.aguardaAnterior()).isTrue();
        assertThat(d.situacao()).isEqualTo(SituacaoVacina.FUTURA);
        assertThat(d.explicacao()).isEqualTo(DOSE_ANTERIOR_60);
        assertThat(dose("penta3", NASC.plusMonths(5)).aguardaAnterior()).isTrue();
    }

    @Test
    void anteriorVencidaHaPoucoAindaCabeAntesDaIdadeDaSeguinte() {
        LocalDate primeiroReforcoVencido = NASC.plusMonths(16);

        DoseResponse d = dose("vipR2", primeiroReforcoVencido, aplicada("vip3", NASC.plusMonths(6)));

        assertThat(d.aguardaAnterior()).isFalse();
        assertThat(d.dataPrevista()).isEqualTo(NASC.plusMonths(48));
        assertThat(d.explicacao()).isNull();
    }

    @Test
    void anteriorQueVenceHojeNaoFazASeguinteEsperar() {
        assertThat(dose("penta2", NASC.plusMonths(2)).aguardaAnterior()).isFalse();
        assertThat(dose("penta2", NASC.plusMonths(2)).dataPrevista()).isEqualTo(NASC.plusMonths(4));
    }

    @Test
    void anteriorComPrazoEncerradoNaoSeguraASeguinte() {
        LocalDate hoje = NASC.plusMonths(13);

        DoseResponse d = dose("pneumoR", hoje);

        assertThat(d.aguardaAnterior()).isFalse();
        assertThat(d.dataPrevista()).isEqualTo(NASC.plusMonths(12));
        assertThat(d.situacao()).isEqualTo(SituacaoVacina.ATRASADA);
    }

    @Test
    void anteriorEncerradaUsaOIntervaloDaUltimaTomada() {
        LocalDate primeira = NASC.plusMonths(11);

        DoseResponse d = dose("pneumoR", NASC.plusMonths(12), aplicada("pneumo1", primeira));

        assertThat(d.dataPrevista()).isEqualTo(primeira.plusDays(60));
        assertThat(d.explicacao()).isEqualTo(DOSE_ANTERIOR_60);
    }

    @Test
    void dataEmpurradaParaDepoisDoPrazoEncerraADose() {
        LocalDate primeira = NASC.plusMonths(11);

        DoseResponse d = dose("pneumo2", primeira.plusDays(1), aplicada("pneumo1", primeira));

        assertThat(d.situacao()).isEqualTo(SituacaoVacina.PRAZO_ENCERRADO);
        assertThat(d.explicacao()).isNull();
    }

    @Test
    void gripeEhAnualAteOsSeisAnos() {
        VacinaAplicada[] emDia = {aplicada("flu1", NASC.plusMonths(6)), aplicada("flu2", NASC.plusMonths(7))};

        assertThat(List.of("flu3", "flu4", "flu5", "flu6", "flu7")).extracting(id -> dose(id, NASC.plusMonths(8), emDia).dataPrevista())
                .containsExactly(NASC.plusMonths(18), NASC.plusMonths(30), NASC.plusMonths(42), NASC.plusMonths(54), NASC.plusMonths(66));
        assertThat(dose("flu3", NASC.plusMonths(8), emDia).dose()).isEqualTo("dose anual");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Gripe 2027", "INFLUENZA", "Vacina da gripe (particular)"})
    void gripeEmOutrasVacinasOcupaADoseDoAno(String nome) {
        LocalDate tomada = NASC.plusMonths(19);
        VacinaAplicada[] registradas = {aplicada("flu1", NASC.plusMonths(6)), aplicada("flu2", NASC.plusMonths(7)), extra(nome, tomada)};

        DoseResponse terceira = dose("flu3", tomada.plusDays(1), registradas);

        assertThat(terceira.situacao()).isEqualTo(SituacaoVacina.APLICADA);
        assertThat(terceira.aplicadaEm()).isEqualTo(tomada);
        assertThat(terceira.lote()).isEqualTo("L1");
        assertThat(terceira.explicacao()).isEqualTo("registrada em Outras vacinas");
        assertThat(dose("flu4", tomada.plusDays(1), registradas).dataPrevista()).isEqualTo(tomada.plusMonths(12));
    }

    @Test
    void variasGripesEmOutrasVacinasOcupamAsDosesPelaData() {
        VacinaAplicada[] registradas = {extra("Gripe", NASC.plusMonths(30)), extra("Gripe", NASC.plusMonths(6)), extra("Gripe", NASC.plusMonths(18))};

        assertThat(List.of("flu1", "flu2", "flu3")).extracting(id -> dose(id, NASC.plusMonths(31), registradas).aplicadaEm())
                .containsExactly(NASC.plusMonths(6), NASC.plusMonths(18), NASC.plusMonths(30));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Haemophilus influenzae b", "Meningocócica B"})
    void outraVacinaNaoContaComoGripe(String nome) {
        assertThat(dose("flu1", NASC.plusMonths(7), extra(nome, NASC.plusMonths(6))).aplicadaEm()).isNull();
    }

    @Test
    void extraSemNomeNaoContaComoGripe() {
        assertThat(dose("flu1", NASC.plusMonths(7), aplicada("extra-abc", NASC.plusMonths(6))).aplicadaEm()).isNull();
    }

    @Test
    void doseAnteriorDoCatalogoSempreVemAntesDaSeguinte() {
        List<String> ids = CatalogoVacinas.DOSES.stream().map(CatalogoVacinas.Dose::id).toList();

        assertThat(CatalogoVacinas.DOSES).filteredOn(d -> d.anterior() != null)
                .allSatisfy(d -> assertThat(ids.indexOf(d.anterior())).isNotNegative().isLessThan(ids.indexOf(d.id())));
    }
}

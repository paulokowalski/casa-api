package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.SaudeDoSolar.AlertaSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.SaudeSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.SituacaoSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.TipoAlertaSolar;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

class SaudeDoSolarTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 23);
    static final LocalDate ONTEM = HOJE.minusDays(1);
    static final LocalDateTime MEIO_DIA = HOJE.atTime(12, 0);

    static SortedMap<LocalDate, Double> diasNormais(int dias, double kwh) {
        SortedMap<LocalDate, Double> totais = new TreeMap<>();
        for (int i = 1; i <= dias; i++) totais.put(HOJE.minusDays(i), kwh);
        return totais;
    }

    static SortedMap<LocalDate, Double> historico() {
        return diasNormais(34, 18.0);
    }

    static SortedMap<LocalDate, Double> conferencia(double ontem, double anteontem) {
        SortedMap<LocalDate, Double> c = new TreeMap<>();
        c.put(ONTEM, ontem);
        c.put(ONTEM.minusDays(1), anteontem);
        return c;
    }

    static SaudeSolar avaliar(LocalDateTime agora, LocalDateTime ultima, SortedMap<LocalDate, Double> totais,
                              SortedMap<LocalDate, Double> conferencia) {
        return SaudeDoSolar.avaliar(agora, Optional.ofNullable(ultima), totais, conferencia);
    }

    static SaudeSolar avaliar(SortedMap<LocalDate, Double> totais) {
        return avaliar(MEIO_DIA, MEIO_DIA.minusMinutes(5), totais, new TreeMap<>());
    }

    static AlertaSolar unico(SaudeSolar s, TipoAlertaSolar tipo) {
        assertThat(s.alertas()).extracting(AlertaSolar::tipo).containsExactly(tipo);
        return s.alertas().getFirst();
    }

    @Test
    void tudoNormalEstaOk() {
        SaudeSolar s = avaliar(MEIO_DIA, MEIO_DIA.minusMinutes(5), historico(), conferencia(17.5, 18.2));

        assertThat(s.situacao()).isEqualTo(SituacaoSolar.OK);
        assertThat(s.alertas()).isEmpty();
        assertThat(s.ultimaLeitura()).isEqualTo(MEIO_DIA.minusMinutes(5));
    }

    @Test
    void semLeituraHaMaisDeUmaHoraDuranteODiaEProblema() {
        SaudeSolar s = avaliar(MEIO_DIA, HOJE.atTime(10, 59), historico(), new TreeMap<>());

        assertThat(s.situacao()).isEqualTo(SituacaoSolar.PROBLEMA);
        AlertaSolar a = unico(s, TipoAlertaSolar.SEM_DADOS);
        assertThat(a.titulo()).isEqualTo("O inversor parou de mandar dados");
        assertThat(a.detalhe()).isEqualTo("Última leitura às 10h59.");
    }

    @Test
    void sessentaMinutosSemLeituraAindaEstaOk() {
        assertThat(avaliar(MEIO_DIA, HOJE.atTime(11, 0), historico(), new TreeMap<>()).alertas()).isEmpty();
    }

    @Test
    void foraDoHorarioDeSolNaoCobraLeitura() {
        LocalDateTime ultima = HOJE.minusDays(1).atTime(17, 0);
        assertThat(avaliar(HOJE.atTime(8, 59), ultima, historico(), new TreeMap<>()).alertas()).isEmpty();
        assertThat(avaliar(HOJE.atTime(16, 0), ultima, historico(), new TreeMap<>()).alertas()).isEmpty();
    }

    @Test
    void ultimaLeituraDeOutroDiaMostraAData() {
        AlertaSolar a = unico(avaliar(HOJE.atTime(9, 30), ONTEM.atTime(17, 40), historico(), new TreeMap<>()),
                TipoAlertaSolar.SEM_DADOS);

        assertThat(a.detalhe()).isEqualTo("Última leitura em 22/12 às 17h40.");
    }

    @Test
    void semNenhumaLeituraRecente() {
        AlertaSolar a = unico(avaliar(MEIO_DIA, null, historico(), new TreeMap<>()), TipoAlertaSolar.SEM_DADOS);

        assertThat(a.detalhe()).isEqualTo("Nenhuma leitura recente.");
    }

    @Test
    void ontemAbaixoDeMeioKwhEProblema() {
        SortedMap<LocalDate, Double> totais = historico();
        totais.put(ONTEM, 0.49);

        SaudeSolar s = avaliar(totais);

        assertThat(s.situacao()).isEqualTo(SituacaoSolar.PROBLEMA);
        AlertaSolar a = unico(s, TipoAlertaSolar.SEM_GERACAO);
        assertThat(a.titulo()).isEqualTo("Ontem os painéis não geraram");
    }

    @Test
    void diaSemGeracaoDizQuantoGerou() {
        SortedMap<LocalDate, Double> totais = historico();
        totais.put(ONTEM, 0.2);

        assertThat(unico(avaliar(totais), TipoAlertaSolar.SEM_GERACAO).detalhe())
                .isEqualTo("Foram 0,2 kWh. Confira o inversor e o disjuntor.");
    }

    @Test
    void ontemComMeioKwhNaoAcusa() {
        SortedMap<LocalDate, Double> totais = historico();
        totais.put(ONTEM, 0.5);

        assertThat(avaliar(totais).alertas()).isEmpty();
    }

    @Test
    void ontemSemNenhumDadoComHistoricoAcusa() {
        SortedMap<LocalDate, Double> totais = historico();
        totais.remove(ONTEM);

        assertThat(unico(avaliar(totais), TipoAlertaSolar.SEM_GERACAO).detalhe())
                .isEqualTo("Foram 0,0 kWh. Confira o inversor e o disjuntor.");
    }

    @Test
    void semHistoricoNenhumNaoAcusaDiaSemGeracao() {
        assertThat(avaliar(new TreeMap<>()).alertas()).isEmpty();
    }

    private static SortedMap<LocalDate, Double> tresDiasA(double kwh) {
        SortedMap<LocalDate, Double> totais = historico();
        for (int i = 1; i <= 3; i++) totais.put(HOJE.minusDays(i), kwh);
        return totais;
    }

    @Test
    void tresDiasAbaixoDe40PorCentoDoNormalEAtencao() {
        SaudeSolar s = avaliar(tresDiasA(18.0 * 0.39));

        assertThat(s.situacao()).isEqualTo(SituacaoSolar.ATENCAO);
        AlertaSolar a = unico(s, TipoAlertaSolar.RENDENDO_POUCO);
        assertThat(a.titulo()).isEqualTo("Os painéis estão rendendo pouco");
        assertThat(a.detalhe()).isEqualTo("Há 3 dias gerando menos de 40% do normal para a época (normal: 18,0 kWh por dia).");
    }

    @Test
    void umDosTresDiasNo40PorCentoNaoAcusa() {
        SortedMap<LocalDate, Double> totais = tresDiasA(18.0 * 0.39);
        totais.put(HOJE.minusDays(2), 18.0 * 0.4);

        assertThat(avaliar(totais).alertas()).isEmpty();
    }

    @Test
    void comMenosDe10DiasDeHistoricoNaoAvaliaORendimento() {
        SortedMap<LocalDate, Double> totais = diasNormais(12, 18.0);
        for (int i = 1; i <= 3; i++) totais.put(HOJE.minusDays(i), 1.0);

        assertThat(avaliar(totais).alertas()).isEmpty();
    }

    static SortedMap<LocalDate, Double> tresDiasBaixosComNormais(double... normais) {
        SortedMap<LocalDate, Double> totais = new TreeMap<>();
        for (int i = 1; i <= 3; i++) totais.put(HOJE.minusDays(i), 1.0);
        for (int i = 0; i < normais.length; i++) totais.put(HOJE.minusDays(4L + i), normais[i]);
        return totais;
    }

    @Test
    void normalEAMedianaDosDiasComQuantidadeImpar() {
        SortedMap<LocalDate, Double> totais = tresDiasBaixosComNormais(10, 100, 10, 20, 10, 20, 10, 20, 10, 20, 20);

        assertThat(unico(avaliar(totais), TipoAlertaSolar.RENDENDO_POUCO).detalhe()).contains("normal: 20,0 kWh");
    }

    @Test
    void normalEAMediaDosDoisDoMeioComQuantidadePar() {
        SortedMap<LocalDate, Double> totais = tresDiasBaixosComNormais(10, 100, 10, 20, 10, 20, 10, 20, 10, 20, 20, 10);

        assertThat(unico(avaliar(totais), TipoAlertaSolar.RENDENDO_POUCO).detalhe()).contains("normal: 15,0 kWh");
    }

    @Test
    void comExatamente10DiasDeHistoricoJaAvaliaORendimento() {
        SortedMap<LocalDate, Double> totais = tresDiasBaixosComNormais(18, 18, 18, 18, 18, 18, 18, 18, 18, 18);

        assertThat(unico(avaliar(totais), TipoAlertaSolar.RENDENDO_POUCO).detalhe()).contains("normal: 18,0 kWh");
    }

    @Test
    void asNoveHorasJaCobraALeitura() {
        SaudeSolar s = avaliar(HOJE.atTime(9, 0), HOJE.minusDays(1).atTime(17, 0), historico(), new TreeMap<>());

        unico(s, TipoAlertaSolar.SEM_DADOS);
    }

    @Test
    void asQuinzeECinquentaENoveAindaCobraALeitura() {
        SaudeSolar s = avaliar(HOJE.atTime(15, 59), HOJE.atTime(14, 0), historico(), new TreeMap<>());

        unico(s, TipoAlertaSolar.SEM_DADOS);
    }

    @Test
    void diasSemDadoFicamForaDoNormal() {
        SortedMap<LocalDate, Double> totais = tresDiasA(5.0);
        for (int i = 4; i <= 20; i++) totais.remove(HOJE.minusDays(i));

        assertThat(unico(avaliar(totais), TipoAlertaSolar.RENDENDO_POUCO).detalhe()).contains("normal: 18,0 kWh");
    }

    @Test
    void hojeNaoEntraNaConta() {
        SortedMap<LocalDate, Double> totais = historico();
        totais.put(HOJE, 0.1);

        assertThat(avaliar(totais).alertas()).isEmpty();
    }

    @Test
    void medidoresDiscordandoDoisDiasEAtencao() {
        SaudeSolar s = avaliar(MEIO_DIA, MEIO_DIA, historico(), conferencia(18.0 * 0.84, 18.0 * 0.84));

        assertThat(s.situacao()).isEqualTo(SituacaoSolar.ATENCAO);
        AlertaSolar a = unico(s, TipoAlertaSolar.MEDIDORES_DISCORDAM);
        assertThat(a.titulo()).isEqualTo("Os medidores da geração discordam");
        assertThat(a.detalhe()).isEqualTo("Ontem: 18,0 e 15,1 kWh.");
    }

    @Test
    void diferencaAbaixoDe15PorCentoNaoAcusa() {
        assertThat(avaliar(MEIO_DIA, MEIO_DIA, historico(), conferencia(18.0 * 0.86, 18.0 * 0.86)).alertas()).isEmpty();
    }

    @Test
    void discordarUmDiaSoNaoAcusa() {
        assertThat(avaliar(MEIO_DIA, MEIO_DIA, historico(), conferencia(10.0, 18.0)).alertas()).isEmpty();
    }

    @Test
    void medidorComPoucaGeracaoNaoEntraNaComparacao() {
        SortedMap<LocalDate, Double> totais = historico();
        totais.put(ONTEM.minusDays(1), 2.0);

        assertThat(avaliar(MEIO_DIA, MEIO_DIA, totais, conferencia(10.0, 1.0)).alertas()).isEmpty();
    }

    @Test
    void semOSegundoMedidorNaoComparaNada() {
        assertThat(avaliar(MEIO_DIA, MEIO_DIA, historico(), new TreeMap<>()).alertas()).isEmpty();
    }

    @Test
    void urgenteEAtencaoJuntosSaoProblemaComOsDois() {
        SaudeSolar s = avaliar(MEIO_DIA, null, historico(), conferencia(10.0, 10.0));

        assertThat(s.situacao()).isEqualTo(SituacaoSolar.PROBLEMA);
        assertThat(s.alertas()).extracting(AlertaSolar::tipo)
                .containsExactly(TipoAlertaSolar.SEM_DADOS, TipoAlertaSolar.MEDIDORES_DISCORDAM);
        assertThat(s.ultimaLeitura()).isNull();
    }
}

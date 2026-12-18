package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Month;
import java.time.Year;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RelatorioAnualTest {

    @Test
    void leOAnoEAProducaoDeCadaMes() {
        var campos = new HashMap<String, String>();
        campos.put("ano", "2024");
        for (int mes = 1; mes <= 12; mes++) campos.put(String.valueOf(mes), (100 + mes) + ".50");

        var relatorio = RelatorioAnual.de(campos);

        assertThat(relatorio.ano()).isEqualTo(Year.of(2024));
        assertThat(relatorio.producaoPorMes()).hasSize(12)
                .containsEntry(Month.JANUARY, new BigDecimal("101.50"))
                .containsEntry(Month.DECEMBER, new BigDecimal("112.50"));
        assertThat(relatorio.producaoPorMes().firstKey()).isEqualTo(Month.JANUARY);
        assertThat(relatorio.producaoPorCompetencia().lastKey()).isEqualTo(Year.of(2024).atMonth(12));
    }

    @Test
    void aceitaVirgulaDecimalESeparadorDeMilhar() {
        var relatorio = RelatorioAnual.de(Map.of("ano", "2024", "1", "1.234,50", "2", "1,234.50", "3", " 382.60 "));

        assertThat(relatorio.producaoPorMes())
                .containsEntry(Month.JANUARY, new BigDecimal("1234.50"))
                .containsEntry(Month.FEBRUARY, new BigDecimal("1234.50"))
                .containsEntry(Month.MARCH, new BigDecimal("382.60"));
    }

    @Test
    void mesesAusentesVaziosOuZeradosFicamDeFora() {
        var campos = new HashMap<String, String>();
        campos.putAll(Map.of("ano", "2024", "1", "50", "2", "0.00", "3", ""));
        campos.put("4", null);

        assertThat(RelatorioAnual.de(campos).producaoPorMes()).containsOnlyKeys(Month.JANUARY);
    }

    @Test
    void recusaAnoAusenteOuInvalido() {
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("1", "100")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Informe o ano do relatório");
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "24", "1", "100")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Ano inválido: 24");
        assertThatThrownBy(() -> RelatorioAnual.de(null))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaCampoQueNaoEMes() {
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "13", "100")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("Campo desconhecido: '13'");
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "total", "100")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("Campo desconhecido: 'total'");
    }

    @Test
    void recusaProducaoNegativaOuQueNaoENumero() {
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "1", "-1")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Produção negativa no mês 1");
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "5", "abc")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Produção inválida no mês 5: abc");
    }

    @Test
    void arredondaParaDuasCasasComoSeraGravado() {
        var relatorio = RelatorioAnual.de(Map.of("ano", "2024", "1", "382.605", "2", "0.004", "3", "9999999.994"));

        assertThat(relatorio.producaoPorMes())
                .containsOnlyKeys(Month.JANUARY, Month.MARCH)
                .containsEntry(Month.JANUARY, new BigDecimal("382.61"))
                .containsEntry(Month.MARCH, new BigDecimal("9999999.99"));
    }

    @Test
    void recusaProducaoAcimaDoQueCabeNaColuna() {
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "4", "1e10")))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("acima do limite no mês 4");
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "4", "9999999.995")))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("acima do limite no mês 4");
    }

    @Test
    void entidadeRecusaOQueOBancoRecusaria() {
        var agora = java.time.Instant.EPOCH;
        var mes = java.time.YearMonth.of(2024, 1);

        assertThat(GeracaoSolarMensal.nova(mes, new BigDecimal("1.005"), agora).getEnergiaKwh()).isEqualTo(new BigDecimal("1.01"));
        assertThatThrownBy(() -> GeracaoSolarMensal.nova(mes, new BigDecimal("0.004"), agora))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("maior que zero");
        assertThatThrownBy(() -> GeracaoSolarMensal.nova(mes, new BigDecimal("10000000"), agora))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("máximo");
    }

    @Test
    void recusaRelatorioSemProducao() {
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "1", "0")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("não tem produção");
    }

    @Test
    void recusaOMesmoMesEmDuasChavesComProducao() {
        assertThatThrownBy(() -> RelatorioAnual.de(Map.of("ano", "2024", "1", "100", " 1", "200")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O mês 1 veio repetido");
    }

    @Test
    void mesmoMesEmDuasChavesValeQuandoUmaEstaZeradaOuVazia() {
        assertThat(RelatorioAnual.de(Map.of("ano", "2024", "1", "100", " 1", "0")).producaoPorMes())
                .containsOnly(Map.entry(Month.JANUARY, new BigDecimal("100.00")));
        assertThat(RelatorioAnual.de(Map.of("ano", "2024", "1", "", " 1", "200")).producaoPorMes())
                .containsOnly(Map.entry(Month.JANUARY, new BigDecimal("200.00")));
    }

    @Test
    void chaveDoMesComEspacosEmVolta() {
        assertThat(RelatorioAnual.de(Map.of("ano", "2024", " 3 ", "382.60")).producaoPorMes())
                .containsOnly(Map.entry(Month.MARCH, new BigDecimal("382.60")));
    }
}

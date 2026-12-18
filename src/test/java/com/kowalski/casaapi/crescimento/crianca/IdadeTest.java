package com.kowalski.casaapi.crescimento.crianca;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;

class IdadeTest {

    private static final LocalDate NASCIMENTO = LocalDate.of(2025, 1, 15);

    private static Crianca crianca(Double semanas) {
        Crianca c = new Crianca();
        com(c, "nascimento", NASCIMENTO);
        com(c, "idadeGestacionalSemanas", semanas);
        return c;
    }

    @Test
    void diasContaDoNascimentoAteAData() {
        assertThat(Idade.dias(NASCIMENTO, NASCIMENTO)).isZero();
        assertThat(Idade.dias(NASCIMENTO, LocalDate.of(2026, 1, 15))).isEqualTo(365);
    }

    @Test
    void prematuroEhAntesDe37Semanas() {
        assertThat(Idade.prematuro(crianca(36.9))).isTrue();
        assertThat(Idade.prematuro(crianca(37.0))).isFalse();
        assertThat(Idade.prematuro(crianca(null))).isFalse();
    }

    @Test
    void correcaoEhOQueFaltouAte40SemanasEmDias() {
        assertThat(Idade.correcao(crianca(32.0))).isEqualTo(56);
        assertThat(Idade.correcao(crianca(34.5))).isEqualTo(39);
        assertThat(Idade.correcao(crianca(38.0))).isZero();
        assertThat(Idade.correcao(crianca(null))).isZero();
    }

    @Test
    void curvaDoPrematuroUsaAIdadeCorrigidaAteDoisAnos() {
        Crianca c = crianca(32.0);

        assertThat(Idade.diasCurva(c, NASCIMENTO.plusDays(60))).isEqualTo(4);
        assertThat(Idade.diasCurva(c, NASCIMENTO.plusDays(729))).isEqualTo(673);
        assertThat(Idade.diasCurva(c, NASCIMENTO.plusDays(730))).isEqualTo(730);
    }

    @Test
    void curvaDeQuemNasceuNoTermoUsaAIdadeReal() {
        assertThat(Idade.diasCurva(crianca(39.0), NASCIMENTO.plusDays(60))).isEqualTo(60);
    }

    @Test
    void diasCorrigidosSoExistemParaPrematuroAteDoisAnos() {
        assertThat(Idade.diasCorrigidos(crianca(32.0), NASCIMENTO.plusDays(729))).isEqualTo(673);
        assertThat(Idade.diasCorrigidos(crianca(32.0), NASCIMENTO.plusDays(730))).isNull();
        assertThat(Idade.diasCorrigidos(crianca(39.0), NASCIMENTO.plusDays(60))).isNull();
    }

    @Test
    void mesCompletaSoNoMesmoDiaDoMesSeguinte() {
        assertThat(Idade.mesesCompletos(NASCIMENTO, LocalDate.of(2025, 2, 14))).isZero();
        assertThat(Idade.mesesCompletos(NASCIMENTO, LocalDate.of(2025, 2, 15))).isEqualTo(1);
        assertThat(Idade.mesesCompletos(NASCIMENTO, LocalDate.of(2026, 1, 14))).isEqualTo(11);
        assertThat(Idade.mesesCompletos(NASCIMENTO, LocalDate.of(2026, 1, 15))).isEqualTo(12);
    }

    @Test
    void mesesCompletosAtravessamAViradaDoAno() {
        LocalDate dezembro = LocalDate.of(2025, 12, 10);

        assertThat(Idade.mesesCompletos(dezembro, LocalDate.of(2026, 1, 9))).isZero();
        assertThat(Idade.mesesCompletos(dezembro, LocalDate.of(2026, 1, 10))).isEqualTo(1);
        assertThat(Idade.mesesCompletos(dezembro, LocalDate.of(2027, 12, 9))).isEqualTo(23);
    }

    @Test
    void mesesCompletosAntesDoNascimentoSaoZero() {
        assertThat(Idade.mesesCompletos(NASCIMENTO, NASCIMENTO.minusDays(1))).isZero();
    }

    @Test
    void textoNoSingularENoPlural() {
        assertThat(Idade.texto(NASCIMENTO, NASCIMENTO)).isEqualTo("0 dias");
        assertThat(Idade.texto(NASCIMENTO, NASCIMENTO.plusDays(1))).isEqualTo("1 dia");
        assertThat(Idade.texto(NASCIMENTO, LocalDate.of(2025, 2, 15))).isEqualTo("1 mês");
        assertThat(Idade.texto(NASCIMENTO, LocalDate.of(2025, 3, 15))).isEqualTo("2 meses");
        assertThat(Idade.texto(NASCIMENTO, LocalDate.of(2026, 1, 15))).isEqualTo("1 ano");
        assertThat(Idade.texto(NASCIMENTO, LocalDate.of(2027, 1, 15))).isEqualTo("2 anos");
    }

    @Test
    void textoJuntaAsPartesComVirgulaEE() {
        assertThat(Idade.texto(NASCIMENTO, LocalDate.of(2025, 2, 20))).isEqualTo("1 mês e 5 dias");
        assertThat(Idade.texto(NASCIMENTO, LocalDate.of(2026, 3, 16))).isEqualTo("1 ano, 2 meses e 1 dia");
        assertThat(Idade.texto(NASCIMENTO, LocalDate.of(2026, 1, 17))).isEqualTo("1 ano e 2 dias");
    }

    @Test
    void textoConcordaComOMesversarioNoFimDoMes() {
        LocalDate dia31 = LocalDate.of(2026, 1, 31);

        assertThat(Idade.mesesCompletos(dia31, LocalDate.of(2026, 2, 28))).isEqualTo(1);
        assertThat(Idade.texto(dia31, LocalDate.of(2026, 2, 27))).isEqualTo("27 dias");
        assertThat(Idade.texto(dia31, LocalDate.of(2026, 2, 28))).isEqualTo("1 mês");
        assertThat(Idade.texto(dia31, LocalDate.of(2026, 3, 1))).isEqualTo("1 mês e 1 dia");
        assertThat(Idade.texto(dia31, LocalDate.of(2026, 3, 31))).isEqualTo("2 meses");
        assertThat(Idade.texto(dia31, LocalDate.of(2026, 4, 30))).isEqualTo("3 meses");
    }

    @Test
    void quemNasceuEm29DeFevereiroFazAnoEm28NosAnosComuns() {
        LocalDate bissexto = LocalDate.of(2024, 2, 29);

        assertThat(Idade.mesesCompletos(bissexto, LocalDate.of(2025, 2, 28))).isEqualTo(12);
        assertThat(Idade.texto(bissexto, LocalDate.of(2025, 2, 28))).isEqualTo("1 ano");
        assertThat(Idade.texto(bissexto, LocalDate.of(2025, 3, 1))).isEqualTo("1 ano e 1 dia");
    }

    @Test
    void textoAntesDoNascimento() {
        assertThat(Idade.texto(NASCIMENTO, NASCIMENTO.minusDays(1))).isEqualTo("antes do nascimento");
    }
}

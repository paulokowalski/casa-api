package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.Programacao.Passo;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ProgramacaoTest {

    private static final LocalDateTime HORA = LocalDateTime.of(2026, 12, 31, 23, 40);

    private static Programacao programada(LocalDateTime tentandoDesde, boolean naoDesligou) {
        return new Programacao("climate.quarto", HORA, tentandoDesde, naoDesligou, null);
    }

    private static Passo passo(Programacao p, LocalDateTime agora) {
        return p.passo("cool", agora);
    }

    @Test
    void esperaAteAHoraEDesligaNaHoraExata() {
        assertThat(passo(programada(null, false), HORA.minusSeconds(1))).isEqualTo(Passo.ESPERAR);
        assertThat(passo(programada(null, false), HORA)).isEqualTo(Passo.DESLIGAR);
    }

    @Test
    void semHoraMarcadaSoEspera() {
        Programacao soLimite = new Programacao("climate.quarto", null, null, false, 16);

        assertThat(soLimite.passo("cool", HORA)).isEqualTo(Passo.ESPERAR);
        assertThat(soLimite.passo("off", HORA)).isEqualTo(Passo.ESPERAR);
    }

    @Test
    void arDesligadoEncerraEmQualquerMomento() {
        assertThat(programada(null, false).passo("off", HORA.minusHours(1))).isEqualTo(Passo.ESQUECER);
        assertThat(programada(HORA, false).passo("off", HORA.plusMinutes(1))).isEqualTo(Passo.ESQUECER);
        assertThat(programada(HORA, true).passo("off", HORA.plusHours(5))).isEqualTo(Passo.ESQUECER);
    }

    @Test
    void quedaDeConexaoOuFaltaDeLeituraNaoCancelaNemImpedeDesligar() {
        for (String modo : new String[]{"unavailable", "unknown", null}) {
            assertThat(programada(null, false).passo(modo, HORA.minusMinutes(1))).isEqualTo(Passo.ESPERAR);
            assertThat(programada(null, false).passo(modo, HORA)).isEqualTo(Passo.DESLIGAR);
        }
    }

    @Test
    void tentaPorDezMinutosEDesiste() {
        LocalDateTime inicio = HORA.plusSeconds(5);

        assertThat(passo(programada(inicio, false), inicio.plusMinutes(10).minusSeconds(1))).isEqualTo(Passo.DESLIGAR);
        assertThat(passo(programada(inicio, false), inicio.plusMinutes(10))).isEqualTo(Passo.DESISTIR);
    }

    @Test
    void atrasoDeAteUmaHoraAindaDesligaEMaiorDesiste() {
        assertThat(passo(programada(null, false), HORA.plusHours(1))).isEqualTo(Passo.DESLIGAR);
        assertThat(passo(programada(null, false), HORA.plusHours(1).plusSeconds(1))).isEqualTo(Passo.DESISTIR);
    }

    @Test
    void atrasadoTambemTentaPorDezMinutos() {
        LocalDateTime inicio = HORA.plusMinutes(58);

        assertThat(passo(programada(inicio, false), HORA.plusMinutes(65))).isEqualTo(Passo.DESLIGAR);
    }

    @Test
    void depoisDeDesistirNaoTentaDeNovo() {
        assertThat(passo(programada(HORA, true), HORA.plusMinutes(11))).isEqualTo(Passo.ESPERAR);
    }

    @Test
    void mostraAHoraComoPendenteOuComoNaoDesligou() {
        assertThat(programada(null, false).desligaEm()).isEqualTo(HORA);
        assertThat(programada(null, false).naoDesligouEm()).isNull();
        assertThat(programada(HORA, true).desligaEm()).isNull();
        assertThat(programada(HORA, true).naoDesligouEm()).isEqualTo(HORA);
    }
}

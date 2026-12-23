package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.agenda.GoogleDtos.Evento;
import com.kowalski.casaapi.agenda.GoogleDtos.Momento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class ConversaoGoogleTest {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static Evento evento(String id, Momento inicio, Momento fim) {
        return new Evento(id, "confirmed", "Reunião", "Escola", "https://calendar.google.com/x", inicio, fim);
    }

    @Test
    void eventoComHoraVemNoFusoDaCasa() {
        var e = evento("a", new Momento(null, "2026-12-10T17:30:00Z", null), new Momento(null, "2026-12-10T18:30:00Z", null));

        var salvo = ConversaoGoogle.deGoogle(7L, "cal", "Trabalho", false, e, FUSO).orElseThrow();

        assertThat(salvo.getData()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(salvo.getHora()).isEqualTo(LocalTime.of(14, 30));
        assertThat(salvo.getDataFim()).isNull();
    }

    @Test
    void eventoDeDiaInteiroDeVariosDiasGuardaOUltimoDia() {
        var e = evento("b", new Momento("2026-12-24", null, null), new Momento("2026-12-27", null, null));

        var salvo = ConversaoGoogle.deGoogle(7L, "cal", "Família", false, e, FUSO).orElseThrow();

        assertThat(salvo.getHora()).isNull();
        assertThat(salvo.getDataFim()).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(ConversaoGoogle.item(salvo).detalhe()).isEqualTo("até 26/12 · Família");
    }

    @Test
    void canceladoOuSemDataNaoEntra() {
        assertThat(ConversaoGoogle.deGoogle(7L, "cal", "x", false,
                new Evento("c", "cancelled", "X", null, null, new Momento("2026-12-10", null, null), null), FUSO)).isEmpty();
        assertThat(ConversaoGoogle.deGoogle(7L, "cal", "x", false, evento("d", null, null), FUSO)).isEmpty();
    }

    @Test
    void eventoDoGoogleAvisaUmaHoraAntesEFeriadoNaoAvisa() {
        var comHora = ConversaoGoogle.deGoogle(7L, "cal", "x", false,
                evento("e", new Momento(null, "2026-12-10T10:00:00-03:00", null), null), FUSO).orElseThrow();
        var natal = ConversaoGoogle.deGoogle(7L, ConversaoGoogle.FERIADOS_DO_BRASIL, "Feriados", true,
                new Evento("n", "confirmed", "Natal", null, null, new Momento("2026-12-25", null, null), null), FUSO).orElseThrow();

        ItemAgenda g = ConversaoGoogle.item(comHora);
        ItemAgenda f = ConversaoGoogle.item(natal);

        assertThat(g.tipo()).isEqualTo(TipoItem.GOOGLE);
        assertThat(g.alerta()).isEqualTo(Alerta.UMA_HORA_ANTES);
        assertThat(g.chave()).startsWith("google:").hasSize("google:".length() + 32);
        assertThat(f.tipo()).isEqualTo(TipoItem.FERIADO);
        assertThat(f.alerta()).isNull();
        assertThat(ConversaoGoogle.vaiParaOGoogle(g)).isFalse();
        assertThat(ConversaoGoogle.vaiParaOGoogle(f)).isFalse();
    }

    @Test
    void contaVaiComoDiaInteiroComValorESemLembrete() {
        ItemAgenda conta = new ItemAgenda("conta:1", TipoItem.CONTA, LocalDate.of(2026, 12, 10), null, "Energia", null, null,
                new BigDecimal("312.40"), false, null, null, "/gestao-financeira");

        var corpo = ConversaoGoogle.paraGoogle(conta, FUSO);

        assertThat(corpo.summary()).isEqualTo("Energia · R$ 312,40");
        assertThat(corpo.start().date()).isEqualTo("2026-12-10");
        assertThat(corpo.end().date()).isEqualTo("2026-12-11");
        assertThat(corpo.transparency()).isEqualTo("transparent");
        assertThat(corpo.reminders().useDefault()).isFalse();
        assertThat(corpo.extendedProperties().privadas()).containsEntry(ConversaoGoogle.CHAVE_CASA, "conta:1");
    }

    @Test
    void compromissoComHoraOcupaUmaHoraEMarcarFeitoMudaOHash() {
        ItemAgenda aberto = new ItemAgenda("compromisso:1", TipoItem.COMPROMISSO, LocalDate.of(2026, 12, 10), LocalTime.of(9, 0),
                "Dentista", "levar exames", "Clínica", null, false, null, Alerta.NO_DIA, "/agenda");
        ItemAgenda feito = new ItemAgenda("compromisso:1", TipoItem.COMPROMISSO, LocalDate.of(2026, 12, 10), LocalTime.of(9, 0),
                "Dentista", "levar exames", "Clínica", null, true, null, Alerta.NO_DIA, "/agenda");

        var corpo = ConversaoGoogle.paraGoogle(aberto, FUSO);

        assertThat(corpo.start().dateTime()).isEqualTo("2026-12-10T09:00:00-03:00");
        assertThat(corpo.end().dateTime()).isEqualTo("2026-12-10T10:00:00-03:00");
        assertThat(corpo.description()).startsWith("levar exames");
        assertThat(corpo.transparency()).isEqualTo("opaque");
        assertThat(ConversaoGoogle.paraGoogle(feito, FUSO).summary()).isEqualTo("✓ Dentista");
        assertThat(ConversaoGoogle.hash(corpo)).isEqualTo(ConversaoGoogle.hash(ConversaoGoogle.paraGoogle(aberto, FUSO)))
                .isNotEqualTo(ConversaoGoogle.hash(ConversaoGoogle.paraGoogle(feito, FUSO)));
    }

    @Test
    void cuidadoDoCarroVaiComCorPropriaESemOcuparODia() {
        ItemAgenda ipva = new ItemAgenda("cuidado:1", TipoItem.CUIDADO, LocalDate.of(2027, 1, 10), null,
                "IPVA · Carro da família", null, null, null, false, null, null, "/carros");

        var corpo = ConversaoGoogle.paraGoogle(ipva, FUSO);

        assertThat(ConversaoGoogle.vaiParaOGoogle(ipva)).isTrue();
        assertThat(corpo.colorId()).isEqualTo("6");
        assertThat(corpo.transparency()).isEqualTo("transparent");
    }

    @Test
    void periodoVaiComoEventoDeDiaInteiroAteOUltimoDia() {
        ItemAgenda ferias = new ItemAgenda("compromisso:2", TipoItem.COMPROMISSO, LocalDate.of(2027, 1, 4), null, "Férias", null,
                null, null, false, null, Alerta.NO_DIA, "/agenda", LocalDate.of(2027, 1, 15));

        var corpo = ConversaoGoogle.paraGoogle(ferias, FUSO);

        assertThat(corpo.start().date()).isEqualTo("2027-01-04");
        assertThat(corpo.end().date()).isEqualTo("2027-01-16");
    }
}

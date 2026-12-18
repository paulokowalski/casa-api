package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AlertasDaAgendaTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    final PessoaService pessoas = mock(PessoaService.class);
    final MinhaAgendaService agenda = mock(MinhaAgendaService.class);
    final AlertaEnviadoRepository enviados = mock(AlertaEnviadoRepository.class);
    final Telegram telegram = mock(Telegram.class);
    final Pessoa pessoa = new Pessoa();

    AlertasDaAgenda alertas(int hora, int minuto) {
        ZoneId fuso = ZoneId.of("America/Sao_Paulo");
        return new AlertasDaAgenda(pessoas, agenda, enviados, telegram,
                Clock.fixed(HOJE.atTime(hora, minuto).atZone(fuso).toInstant(), fuso));
    }

    @BeforeEach
    void preparar() {
        com(pessoa, "id", 7L);
        pessoa.definirTelegram("123456");
        when(telegram.disponivel()).thenReturn(true);
        when(telegram.enviar(anyString(), anyString())).thenReturn(true);
        when(pessoas.comTelegram()).thenReturn(List.of(pessoa));
    }

    static ItemAgenda compromisso(LocalDate data, LocalTime hora, Alerta alerta) {
        UUID id = UUID.randomUUID();
        return new ItemAgenda("compromisso:" + id, TipoItem.COMPROMISSO, data, hora, "Dentista", "obs secreta", "Clínica", null,
                false, id, alerta, "/agenda");
    }

    static ItemAgenda conta(LocalDate data, boolean paga) {
        return new ItemAgenda("conta:" + UUID.randomUUID(), TipoItem.CONTA, data, null, "Energia", null, null,
                new BigDecimal("312.40"), paga, null, null, "/gestao-financeira");
    }

    @Test
    void mandaQuandoChegaAHoraEUmaVezSo() {
        ItemAgenda c = compromisso(HOJE, LocalTime.of(14, 30), Alerta.UMA_HORA_ANTES);
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(1))).thenReturn(List.of(c));

        alertas(13, 0).enviarPendentes();
        verify(telegram, never()).enviar(anyString(), anyString());

        alertas(13, 30).enviarPendentes();
        verify(telegram).enviar("123456", "📅 Daqui a 1 h: Dentista às 14:30 · Clínica");
        verify(enviados).save(any());

        when(enviados.existsById(any())).thenReturn(true);
        alertas(13, 35).enviarPendentes();
        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void contaAvisaNaVesperaENoDiaComValor() {
        ItemAgenda amanha = conta(HOJE.plusDays(1), false);
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(1))).thenReturn(List.of(amanha));

        alertas(19, 0).enviarPendentes();

        verify(telegram).enviar("123456", "💸 Amanhã vence: Energia, R$ 312,40");
        assertThat(AlertasDaAgenda.envios(amanha, HOJE)).extracting(AlertasDaAgenda.Envio::momento)
                .containsExactly(HOJE.atTime(19, 0), HOJE.plusDays(1).atTime(8, 0));
    }

    @Test
    void contaPagaECompromissoFeitoNaoAvisam() {
        ItemAgenda feito = new ItemAgenda("compromisso:x", TipoItem.COMPROMISSO, HOJE, null, "Feito", null, null, null, true,
                UUID.randomUUID(), Alerta.NO_DIA, "/agenda");
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(1))).thenReturn(List.of(conta(HOJE, true), feito));

        alertas(9, 0).enviarPendentes();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void alertaPerdidoHaMaisDeSeisHorasNaoSai() {
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(1))).thenReturn(List.of(compromisso(HOJE, null, Alerta.NO_DIA)));

        alertas(15, 0).enviarPendentes();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void falhaNoTelegramTentaDeNovo() {
        when(telegram.enviar(anyString(), anyString())).thenReturn(false);
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(1))).thenReturn(List.of(compromisso(HOJE, null, Alerta.NO_DIA)));

        alertas(8, 5).enviarPendentes();

        verify(enviados, never()).save(any());
    }

    @Test
    void mudarAHoraMudaAChaveDoAlerta() {
        ItemAgenda antes = compromisso(HOJE, LocalTime.of(10, 0), Alerta.NA_HORA);
        ItemAgenda depois = new ItemAgenda(antes.chave(), antes.tipo(), antes.data(), LocalTime.of(11, 0), antes.titulo(),
                null, null, null, false, antes.compromissoId(), Alerta.NA_HORA, "/agenda");

        assertThat(AlertasDaAgenda.envios(antes, HOJE).getFirst().chave())
                .isNotEqualTo(AlertasDaAgenda.envios(depois, HOJE).getFirst().chave());
    }

    @Test
    void compromissoDepoisDaUltimaRodadaDoDiaSaiAMeiaNoite() {
        LocalDate ontem = HOJE.minusDays(1);
        ItemAgenda tarde = compromisso(ontem, LocalTime.of(23, 58), Alerta.NA_HORA);
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(1))).thenReturn(List.of(tarde));

        alertas(0, 0).enviarPendentes();

        verify(telegram).enviar("123456", "📅 Agora: Dentista às 23:58 · Clínica");
    }

    @Test
    void eventoDoGoogleAvisaEFeriadoNao() {
        ItemAgenda reuniao = new ItemAgenda("google:a", TipoItem.GOOGLE, HOJE, LocalTime.of(15, 0), "Reunião", null, "Escola",
                null, false, null, Alerta.UMA_HORA_ANTES, "https://calendar.google.com");
        ItemAgenda natal = new ItemAgenda("google:n", TipoItem.FERIADO, HOJE, null, "Natal", null, null, null, false, null, null,
                "https://calendar.google.com");
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(1))).thenReturn(List.of(reuniao, natal));

        alertas(14, 0).enviarPendentes();

        verify(telegram).enviar("123456", "📆 Daqui a 1 h: Reunião às 15:00 · Escola");
        assertThat(AlertasDaAgenda.envios(natal, HOJE)).isEmpty();
        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void semBotConfiguradoNaoFazNada() {
        when(telegram.disponivel()).thenReturn(false);

        alertas(8, 0).enviarPendentes();

        verifyNoInteractions(agenda);
    }
}

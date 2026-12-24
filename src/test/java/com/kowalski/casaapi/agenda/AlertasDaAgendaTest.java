package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoDoCarro;
import com.kowalski.casaapi.veiculo.CuidadoService;
import com.kowalski.casaapi.veiculo.SituacaoDoCuidado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AlertasDaAgendaTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    static final LocalDateTime AGORA = HOJE.atStartOfDay();
    final PessoaService pessoas = mock(PessoaService.class);
    final MinhaAgendaService agenda = mock(MinhaAgendaService.class);
    final AvisosDoCuidado avisosDoCuidado = mock(AvisosDoCuidado.class);
    final AlertaEnviadoRepository enviados = mock(AlertaEnviadoRepository.class);
    final Telegram telegram = mock(Telegram.class);
    final Pessoa pessoa = new Pessoa();

    AlertasDaAgenda alertas(int hora, int minuto) {
        ZoneId fuso = ZoneId.of("America/Sao_Paulo");
        return new AlertasDaAgenda(pessoas, agenda, avisosDoCuidado, enviados, telegram,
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
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(c));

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
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(amanha));

        alertas(19, 0).enviarPendentes();

        verify(telegram).enviar("123456", "💸 Amanhã vence: Energia, R$ 312,40");
        assertThat(AlertasDaAgenda.envios(amanha, AGORA)).extracting(AlertasDaAgenda.Envio::momento)
                .containsExactly(HOJE.atTime(19, 0), HOJE.plusDays(1).atTime(8, 0));
    }

    static ItemAgenda daCrianca(TipoItem tipo, String titulo, LocalDate data) {
        return new ItemAgenda(tipo + ":x", tipo, data, null, titulo, null, null, null, false, null, null, "/crescimento");
    }

    @Test
    void vacinaAvisaSeteDiasAntesENoDia() {
        ItemAgenda vacina = daCrianca(TipoItem.VACINA, "3 vacinas", HOJE.plusDays(7));
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(vacina));

        alertas(7, 55).enviarPendentes();
        verify(telegram, never()).enviar(anyString(), anyString());

        alertas(8, 0).enviarPendentes();
        verify(telegram).enviar("123456", "💉 Em 7 dias: 3 vacinas (09/12/2026)");
        assertThat(AlertasDaAgenda.envios(vacina, AGORA)).extracting(AlertasDaAgenda.Envio::momento, AlertasDaAgenda.Envio::texto)
                .containsExactly(tuple(HOJE.atTime(8, 0), "💉 Em 7 dias: 3 vacinas (09/12/2026)"),
                        tuple(HOJE.plusDays(7).atTime(8, 0), "💉 Hoje: 3 vacinas"));
        assertThat(AlertasDaAgenda.envios(vacina, AGORA)).extracting(AlertasDaAgenda.Envio::chave).doesNotHaveDuplicates();
    }

    @Test
    void mesversarioContinuaAvisandoSoNoDia() {
        assertThat(AlertasDaAgenda.envios(daCrianca(TipoItem.MESVERSARIO, "6 meses", HOJE), AGORA))
                .extracting(AlertasDaAgenda.Envio::texto).containsExactly("🎂 Hoje: 6 meses");
    }

    @Test
    void contaPagaECompromissoFeitoNaoAvisam() {
        ItemAgenda feito = new ItemAgenda("compromisso:x", TipoItem.COMPROMISSO, HOJE, null, "Feito", null, null, null, true,
                UUID.randomUUID(), Alerta.NO_DIA, "/agenda");
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(conta(HOJE, true), feito));

        alertas(9, 0).enviarPendentes();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void alertaPerdidoHaMaisDeSeisHorasNaoSai() {
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(compromisso(HOJE, null, Alerta.NO_DIA)));

        alertas(15, 0).enviarPendentes();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void falhaNoTelegramTentaDeNovo() {
        when(telegram.enviar(anyString(), anyString())).thenReturn(false);
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(compromisso(HOJE, null, Alerta.NO_DIA)));

        alertas(8, 5).enviarPendentes();

        verify(enviados, never()).save(any());
    }

    @Test
    void mudarAHoraMudaAChaveDoAlerta() {
        ItemAgenda antes = compromisso(HOJE, LocalTime.of(10, 0), Alerta.NA_HORA);
        ItemAgenda depois = new ItemAgenda(antes.chave(), antes.tipo(), antes.data(), LocalTime.of(11, 0), antes.titulo(),
                null, null, null, false, antes.compromissoId(), Alerta.NA_HORA, "/agenda");

        assertThat(AlertasDaAgenda.envios(antes, AGORA).getFirst().chave())
                .isNotEqualTo(AlertasDaAgenda.envios(depois, AGORA).getFirst().chave());
    }

    @Test
    void compromissoDepoisDaUltimaRodadaDoDiaSaiAMeiaNoite() {
        LocalDate ontem = HOJE.minusDays(1);
        ItemAgenda tarde = compromisso(ontem, LocalTime.of(23, 58), Alerta.NA_HORA);
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(tarde));

        alertas(0, 0).enviarPendentes();

        verify(telegram).enviar("123456", "📅 Agora: Dentista às 23:58 · Clínica");
    }

    @Test
    void eventoDoGoogleAvisaEFeriadoNao() {
        ItemAgenda reuniao = new ItemAgenda("google:a", TipoItem.GOOGLE, HOJE, LocalTime.of(15, 0), "Reunião", null, "Escola",
                null, false, null, Alerta.UMA_HORA_ANTES, "https://calendar.google.com");
        ItemAgenda natal = new ItemAgenda("google:n", TipoItem.FERIADO, HOJE, null, "Natal", null, null, null, false, null, null,
                "https://calendar.google.com");
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(reuniao, natal));

        alertas(14, 0).enviarPendentes();

        verify(telegram).enviar("123456", "📆 Daqui a 1 h: Reunião às 15:00 · Escola");
        assertThat(AlertasDaAgenda.envios(natal, AGORA)).isEmpty();
        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void eventoDoGoogleDeVariosDiasAvisaSoNoPrimeiroDia() {
        ItemAgenda viagem = new ItemAgenda("google:v", TipoItem.GOOGLE, HOJE, LocalTime.of(15, 0), "Viagem", null, null,
                null, false, null, Alerta.UMA_HORA_ANTES, "https://calendar.google.com", HOJE.plusDays(3));
        ItemAgenda jaComecou = new ItemAgenda("google:c", TipoItem.GOOGLE, HOJE.minusDays(2), null, "Congresso", null, null,
                null, false, null, Alerta.NO_DIA, "https://calendar.google.com", HOJE.plusDays(3));
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(viagem, jaComecou));

        alertas(8, 0).enviarPendentes();
        verify(telegram, never()).enviar(anyString(), anyString());

        alertas(14, 0).enviarPendentes();
        verify(telegram).enviar("123456", "📆 Daqui a 1 h: Viagem às 15:00");
        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void cuidadoDoCarroSaiPelosAvisosDeleUmaVezSo() {
        String chave = "cuidado:x:2027-01-01:30";
        when(avisosDoCuidado.para(pessoa, HOJE)).thenReturn(List.of(
                new AlertasDaAgenda.Envio(chave, HOJE.atTime(8, 0), "🚗 Vence em 30 dias: IPVA · Carro da família (01/01/2027)"),
                new AlertasDaAgenda.Envio("cuidado:x:2027-01-01:7", HOJE.plusDays(23).atTime(8, 0), "ainda não")));

        alertas(7, 55).enviarPendentes();
        verify(telegram, never()).enviar(anyString(), anyString());

        alertas(8, 0).enviarPendentes();
        verify(telegram).enviar("123456", "🚗 Vence em 30 dias: IPVA · Carro da família (01/01/2027)");

        when(enviados.existsById(new AlertaEnviado.Id(7L, chave))).thenReturn(true);
        alertas(8, 5).enviarPendentes();
        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void cuidadoNaAgendaNaoGeraUmSegundoAviso() {
        ItemAgenda ipva = new ItemAgenda("cuidado:x", TipoItem.CUIDADO, HOJE, null, "IPVA · Carro da família", null, null, null,
                false, null, null, "/carros");

        assertThat(AlertasDaAgenda.envios(ipva, AGORA)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(names = {"PROXIMO", "VENCIDO"})
    void avisoPorQuilometragemSaiUmaVezEVoltaASairDepoisDeCorrigirOEngano(SituacaoDoCuidado engano) {
        com(pessoa, "papel", Papel.ADMIN);
        var cuidados = mock(CuidadoService.class);
        guardarOsEnviados();
        var alertas = new AlertasDaAgenda(pessoas, agenda, new AvisosDoCuidado(cuidados), enviados, telegram,
                Clock.fixed(HOJE.atTime(9, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(), ZoneId.of("America/Sao_Paulo")));
        UUID id = UUID.randomUUID();

        when(cuidados.emAberto()).thenReturn(revisao(id, engano));
        alertas.enviarPendentes();
        alertas.enviarPendentes();
        verify(telegram, times(1)).enviar(anyString(), anyString());

        when(cuidados.emAberto()).thenReturn(revisao(id, SituacaoDoCuidado.EM_DIA));
        alertas.enviarPendentes();
        verify(telegram, times(1)).enviar(anyString(), anyString());

        when(cuidados.emAberto()).thenReturn(revisao(id, engano));
        alertas.enviarPendentes();
        alertas.enviarPendentes();
        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    private static List<CuidadoDoCarro> revisao(UUID id, SituacaoDoCuidado porQuilometragem) {
        return List.of(new CuidadoDoCarro(id, "Carro da família", "Revisão", null, 50_000, porQuilometragem));
    }

    private void guardarOsEnviados() {
        Set<AlertaEnviado.Id> guardados = new HashSet<>();
        when(enviados.existsById(any())).thenAnswer(chamada -> guardados.contains(chamada.<AlertaEnviado.Id>getArgument(0)));
        when(enviados.save(any())).thenAnswer(chamada -> {
            AlertaEnviado enviado = chamada.getArgument(0);
            guardados.add(enviado.getId());
            return enviado;
        });
        doAnswer(chamada -> {
            chamada.<Iterable<AlertaEnviado.Id>>getArgument(0).forEach(guardados::remove);
            return null;
        }).when(enviados).deleteAllById(any());
    }

    @Test
    void aLimpezaApagaOsDeMaisDe60DiasMenosOsPorQuilometragem() {
        alertas(3, 40).limparAntigos();

        verify(enviados).apagarAntesDe(HOJE.minusDays(60).atTime(3, 40).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(),
                AvisosDoCuidado.CHAVES_POR_QUILOMETRAGEM);
    }

    @Test
    void semBotConfiguradoNaoFazNada() {
        when(telegram.disponivel()).thenReturn(false);

        alertas(8, 0).enviarPendentes();

        verifyNoInteractions(agenda);
    }

    @Test
    void consultaAvisaNaVesperaENoDiaComAHoraSeTiver() {
        ItemAgenda comHora = new ItemAgenda("consulta:x", TipoItem.CONSULTA, HOJE.plusDays(1), LocalTime.of(14, 30),
                "Consulta · Fulana", "Dra. Teste", null, null, false, null, null, "/crescimento");

        assertThat(AlertasDaAgenda.envios(comHora, AGORA)).extracting(AlertasDaAgenda.Envio::momento, AlertasDaAgenda.Envio::texto)
                .containsExactly(tuple(HOJE.atTime(19, 0), "🩺 Amanhã: Consulta · Fulana às 14:30"),
                        tuple(HOJE.plusDays(1).atTime(8, 0), "🩺 Hoje: Consulta · Fulana às 14:30"));
        assertThat(AlertasDaAgenda.envios(daCrianca(TipoItem.CONSULTA, "Consulta · Fulana", HOJE), AGORA))
                .extracting(AlertasDaAgenda.Envio::texto).contains("🩺 Hoje: Consulta · Fulana");
    }

    static ItemAgenda marcado(LocalDateTime em, LocalTime hora, Alerta alerta) {
        return new ItemAgenda("compromisso:x", TipoItem.COMPROMISSO, HOJE, hora, "Dentista", null, null, null, false,
                UUID.randomUUID(), alerta, "/agenda", null, Repeticao.NAO, null, null, em);
    }

    private void naAgenda(ItemAgenda item) {
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(item));
    }

    @Test
    void marcadoDepoisDoHorarioDoAlertaAvisaUmaHoraAntes() {
        naAgenda(marcado(HOJE.atTime(15, 0), LocalTime.of(18, 0), Alerta.NO_DIA));

        alertas(15, 5).enviarPendentes();
        alertas(16, 55).enviarPendentes();
        verify(telegram, never()).enviar(anyString(), anyString());

        alertas(17, 0).enviarPendentes();
        verify(telegram).enviar("123456", "📅 Daqui a 1 h: Dentista às 18:00");
    }

    @Test
    void marcadoHojeSemHoraDepoisDasOitoNaoAvisa() {
        naAgenda(marcado(HOJE.atTime(10, 0), null, Alerta.NO_DIA));

        alertas(10, 5).enviarPendentes();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void editarDepoisDeAvisadoNaoAvisaDeNovo() {
        guardarOsEnviados();
        naAgenda(marcado(HOJE.minusDays(3).atTime(10, 0), LocalTime.of(18, 0), Alerta.NO_DIA));
        alertas(8, 0).enviarPendentes();

        naAgenda(marcado(HOJE.atTime(9, 0), LocalTime.of(18, 0), Alerta.NO_DIA));
        alertas(17, 0).enviarPendentes();

        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void mudarAHoraDepoisDeAvisadoAvisaDeNovo() {
        guardarOsEnviados();
        naAgenda(marcado(HOJE.minusDays(3).atTime(10, 0), LocalTime.of(18, 0), Alerta.NO_DIA));
        alertas(8, 0).enviarPendentes();

        naAgenda(marcado(HOJE.atTime(9, 0), LocalTime.of(19, 0), Alerta.NO_DIA));
        alertas(18, 0).enviarPendentes();

        verify(telegram).enviar("123456", "📅 Daqui a 1 h: Dentista às 19:00");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "13:39 | 📅 Daqui a 1 h: Dentista às 14:30 · Clínica",
            "13:40 | 📅 Daqui a 1 h: Dentista às 14:30 · Clínica",
            "13:41 | 📅 Hoje: Dentista às 14:30 · Clínica",
            "14:30 | 📅 Hoje: Dentista às 14:30 · Clínica",
            "14:31 | 📅 Já passou: Dentista às 14:30 · Clínica (aviso atrasado)",
            "19:30 | 📅 Já passou: Dentista às 14:30 · Clínica (aviso atrasado)"
    })
    void avisoAtrasadoDizAVerdade(LocalTime envio, String texto) {
        naAgenda(compromisso(HOJE, LocalTime.of(14, 30), Alerta.UMA_HORA_ANTES));

        alertas(envio.getHour(), envio.getMinute()).enviarPendentes();

        verify(telegram).enviar("123456", texto);
    }

    @Test
    void atrasadoMaisDeSeisHorasNaoSaiMesmoComHora() {
        naAgenda(compromisso(HOJE, LocalTime.of(14, 30), Alerta.UMA_HORA_ANTES));

        alertas(19, 31).enviarPendentes();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void vesperaEnviadaDepoisDaMeiaNoiteDizHoje() {
        when(agenda.itensDa(pessoa, HOJE.minusDays(1), HOJE.plusDays(7))).thenReturn(List.of(
                compromisso(HOJE, null, Alerta.NA_VESPERA), conta(HOJE, false)));

        alertas(0, 30).enviarPendentes();

        verify(telegram).enviar("123456", "📅 Hoje: Dentista · Clínica");
        verify(telegram).enviar("123456", "💸 Hoje vence: Energia, R$ 312,40");
    }

    @ParameterizedTest
    @CsvSource({"07:30, 06:30", "08:59, 07:59", "09:00, 08:00", "14:30, 08:00"})
    void consultaCedoAvisaUmaHoraAntesNoDia(LocalTime hora, LocalTime aviso) {
        ItemAgenda consulta = new ItemAgenda("consulta:x", TipoItem.CONSULTA, HOJE, hora, "Consulta · Fulana", null, null, null,
                false, null, null, "/crescimento");

        assertThat(AlertasDaAgenda.envios(consulta, AGORA)).extracting(AlertasDaAgenda.Envio::momento)
                .containsExactly(HOJE.minusDays(1).atTime(19, 0), HOJE.atTime(aviso));
    }

    @Test
    void consultaQueJaPassouSaiComoAtrasada() {
        naAgenda(new ItemAgenda("consulta:x", TipoItem.CONSULTA, HOJE, LocalTime.of(10, 0), "Consulta · Fulana", null, null,
                null, false, null, null, "/crescimento"));

        alertas(11, 0).enviarPendentes();

        verify(telegram).enviar("123456", "🩺 Já passou: Consulta · Fulana às 10:00 (aviso atrasado)");
    }
}

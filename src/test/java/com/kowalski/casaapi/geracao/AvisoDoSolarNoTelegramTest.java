package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.agenda.Telegram;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.geracao.SaudeDoSolar.AlertaSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.SaudeSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.SituacaoSolar;
import com.kowalski.casaapi.geracao.SaudeDoSolar.TipoAlertaSolar;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AvisoDoSolarNoTelegramTest {

    final GeracaoService geracao = mock(GeracaoService.class);
    final PessoaService pessoas = mock(PessoaService.class);
    final Telegram telegram = mock(Telegram.class);
    final AvisoDoSolarNoTelegram aviso = new AvisoDoSolarNoTelegram(geracao, pessoas, telegram);

    static final AlertaSolar SEM_DADOS = new AlertaSolar(TipoAlertaSolar.SEM_DADOS, "O inversor parou de mandar dados",
            "Última leitura às 10h12.");
    static final AlertaSolar RENDENDO_POUCO = new AlertaSolar(TipoAlertaSolar.RENDENDO_POUCO,
            "Os painéis estão rendendo pouco", "Há 3 dias gerando pouco.");

    static Pessoa pessoa(String chat, boolean admin) {
        Pessoa p = new Pessoa();
        p.definirTelegram(chat);
        if (admin) p.definirPapel(Papel.ADMIN);
        return p;
    }

    static SaudeSolar com(AlertaSolar... alertas) {
        return new SaudeSolar(alertas.length == 0 ? SituacaoSolar.OK : SituacaoSolar.PROBLEMA, List.of(alertas), null);
    }

    static final LocalDateTime DEZ_E_DOZE = LocalDateTime.of(2026, 12, 23, 10, 12);

    static SaudeSolar comLeitura(LocalDateTime ultimaLeitura, AlertaSolar... alertas) {
        return new SaudeSolar(alertas.length == 0 ? SituacaoSolar.OK : SituacaoSolar.PROBLEMA, List.of(alertas),
                ultimaLeitura);
    }

    @BeforeEach
    void preparar() {
        when(telegram.disponivel()).thenReturn(true);
        when(telegram.enviar(anyString(), anyString())).thenReturn(true);
        when(pessoas.comTelegram()).thenReturn(List.of(pessoa("111", true), pessoa("222", false)));
    }

    @Test
    void avisaSoOsAdminsComOIconeDaGravidade() {
        when(geracao.saude()).thenReturn(com(SEM_DADOS, RENDENDO_POUCO));

        aviso.avisar();

        verify(telegram).enviar("111", "🔴 O inversor parou de mandar dados\n\nÚltima leitura às 10h12.");
        verify(telegram).enviar("111", "⚠️ Os painéis estão rendendo pouco\n\nHá 3 dias gerando pouco.");
        verify(telegram, never()).enviar(eq("222"), anyString());
    }

    @Test
    void naoRepeteEnquantoOProblemaContinua() {
        when(geracao.saude()).thenReturn(com(SEM_DADOS),
                com(new AlertaSolar(TipoAlertaSolar.SEM_DADOS, "O inversor parou de mandar dados", "Última leitura às 10h12.")));

        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void avisaDeNovoDepoisQueOProblemaSomeEVolta() {
        when(geracao.saude()).thenReturn(com(RENDENDO_POUCO), com(), com(RENDENDO_POUCO));

        aviso.avisar();
        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void comOHomeAssistantForaNaoAvisaNada() {
        when(geracao.saude()).thenThrow(new ServicoIndisponivelException("fora", null));

        aviso.avisar();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void semTelegramConfiguradoNemConsultaASaude() {
        when(telegram.disponivel()).thenReturn(false);

        aviso.avisar();

        verify(geracao, never()).saude();
    }

    @Test
    void seNinguemRecebeuTentaDeNovoNaProximaRodada() {
        when(geracao.saude()).thenReturn(com(SEM_DADOS));
        when(telegram.enviar(anyString(), anyString())).thenReturn(false, true);

        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void inversorMudoPorDiasAvisaUmaVezSo() {
        when(geracao.saude()).thenReturn(comLeitura(DEZ_E_DOZE, SEM_DADOS), comLeitura(DEZ_E_DOZE),
                comLeitura(DEZ_E_DOZE, SEM_DADOS));

        aviso.avisar();
        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void inversorMudoQuandoALeituraSaiDoHistoricoNaoAvisaDeNovo() {
        when(geracao.saude()).thenReturn(comLeitura(DEZ_E_DOZE, SEM_DADOS), comLeitura(null),
                comLeitura(null, SEM_DADOS));

        aviso.avisar();
        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void inversorQueVoltaAMandarDadosEParaDeNovoAvisaDeNovo() {
        when(geracao.saude()).thenReturn(comLeitura(DEZ_E_DOZE, SEM_DADOS), comLeitura(DEZ_E_DOZE.plusDays(1)),
                comLeitura(DEZ_E_DOZE.plusDays(1), SEM_DADOS));

        aviso.avisar();
        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void semNenhumAdminComTelegramTentaDeNovoNaProximaRodada() {
        when(pessoas.comTelegram()).thenReturn(List.of(pessoa("222", false)), List.of(pessoa("111", true)));
        when(geracao.saude()).thenReturn(com(RENDENDO_POUCO));

        aviso.avisar();
        aviso.avisar();

        verify(telegram, never()).enviar(eq("222"), anyString());
        verify(telegram, times(1)).enviar(eq("111"), anyString());
    }

    @Test
    void falhaParaUmDosAdminsNaoImpedeOOutroNemRepeteOAviso() {
        when(pessoas.comTelegram()).thenReturn(List.of(pessoa("111", true), pessoa("333", true)));
        when(telegram.enviar(eq("111"), anyString())).thenReturn(false);
        when(geracao.saude()).thenReturn(com(RENDENDO_POUCO));

        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(1)).enviar(eq("111"), anyString());
        verify(telegram, times(1)).enviar(eq("333"), anyString());
    }
}

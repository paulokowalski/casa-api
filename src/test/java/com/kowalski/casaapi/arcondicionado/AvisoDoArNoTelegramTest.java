package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.agenda.Telegram;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Alerta;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Nivel;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.TipoAlerta;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AvisoDoArNoTelegramTest {

    final ArCondicionadoService ar = mock(ArCondicionadoService.class);
    final PessoaService pessoas = mock(PessoaService.class);
    final Telegram telegram = mock(Telegram.class);
    final AvisoDoArNoTelegram aviso = new AvisoDoArNoTelegram(ar, pessoas, telegram);
    final Pessoa admin = pessoa("111", true);
    final Pessoa morador = pessoa("222", false);

    static final Alerta QUARTO_NO_MAXIMO = new Alerta("climate.quarto", "Quarto", Nivel.CRITICO,
            TipoAlerta.COMPRESSOR_NO_MAXIMO, "Quarto: compressor no máximo há 1h 5min",
            "Ambiente em 25,0 °C e ajustado em 23,0 °C. Deixe o ajustado perto de 25 °C.",
            LocalDateTime.of(2026, 12, 14, 13, 0));

    static Pessoa pessoa(String chat, boolean admin) {
        Pessoa p = new Pessoa();
        p.definirTelegram(chat);
        if (admin) p.definirPapel(Papel.ADMIN);
        return p;
    }

    static Agora com(Alerta... alertas) {
        return new Agora(List.of(), List.of(alertas));
    }

    @BeforeEach
    void preparar() {
        when(telegram.disponivel()).thenReturn(true);
        when(telegram.enviar(anyString(), anyString())).thenReturn(true);
        when(pessoas.comTelegram()).thenReturn(List.of(admin, morador));
    }

    @Test
    void compressorNoMaximoAvisaSoOsAdminsComTituloEDica() {
        when(ar.agora()).thenReturn(com(QUARTO_NO_MAXIMO));

        aviso.avisar();

        verify(telegram).enviar("111", "🔥 Quarto: compressor no máximo há 1h 5min\n\n"
                + "Ambiente em 25,0 °C e ajustado em 23,0 °C. Deixe o ajustado perto de 25 °C.");
        verify(telegram, never()).enviar(eq("222"), anyString());
    }

    @Test
    void naoRepeteEnquantoContinuaNoMaximo() {
        when(ar.agora()).thenReturn(com(QUARTO_NO_MAXIMO));

        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void avisaDeNovoQuandoSaiDoMaximoEVolta() {
        when(ar.agora()).thenReturn(com(QUARTO_NO_MAXIMO), com(), com(QUARTO_NO_MAXIMO));

        aviso.avisar();
        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void cadaArTemOProprioAviso() {
        Alerta sala = new Alerta("climate.sala", "Sala", Nivel.CRITICO, TipoAlerta.COMPRESSOR_NO_MAXIMO,
                "Sala: compressor no máximo há 1h", "Detalhe.", LocalDateTime.of(2026, 12, 14, 13, 0));
        when(ar.agora()).thenReturn(com(QUARTO_NO_MAXIMO), com(QUARTO_NO_MAXIMO, sala));

        aviso.avisar();
        aviso.avisar();

        verify(telegram).enviar("111", "🔥 Sala: compressor no máximo há 1h\n\nDetalhe.");
        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void outrosAlertasNaoVaoParaOTelegram() {
        when(ar.agora()).thenReturn(com(
                new Alerta("climate.quarto", "Quarto", Nivel.AVISO, TipoAlerta.AJUSTE_BAIXO, "t", "d", null),
                new Alerta("climate.quarto", "Quarto", Nivel.AVISO, TipoAlerta.SEM_LEITURA, "t", "d", null),
                new Alerta("climate.quarto", "Quarto", Nivel.AVISO, TipoAlerta.SEM_CONEXAO, "t", "d", null)));

        aviso.avisar();

        verify(telegram, never()).enviar(anyString(), anyString());
    }

    static final Alerta LIGADO_DEMAIS = new Alerta("climate.quarto", "Quarto", Nivel.AVISO, TipoAlerta.LIGADO_DEMAIS,
            "Quarto: ligado há 16h00", "Passou do limite.", LocalDateTime.of(2026, 12, 14, 13, 0));
    static final Alerta NAO_DESLIGOU = new Alerta("climate.quarto", "Quarto", Nivel.CRITICO, TipoAlerta.NAO_DESLIGOU,
            "Quarto: não desligou às 23:40", "Confira o aparelho.", LocalDateTime.of(2026, 12, 14, 23, 40));

    static Agora quarto(String modo, boolean desatualizado, Alerta... alertas) {
        long semConexao = "unavailable".equals(modo) ? 3 : 0;
        LocalDateTime em = LocalDateTime.of(2026, 12, 14, 13, 0);
        return new Agora(List.of(new ArCondicionadoDtos.Aparelho("climate.quarto", "Quarto", modo, Esforco.ligado(modo),
                null, null, null, Esforco.SEM_DADOS, em, desatualizado, em, false, 0, 0, semConexao, null, null, null, null,
                null, null, 16)), List.of(alertas));
    }

    @Test
    void ligadoDemaisENaoDesligouVaoUmaVezCadaUm() {
        when(ar.agora()).thenReturn(quarto("cool", false, NAO_DESLIGOU, LIGADO_DEMAIS));

        aviso.avisar();
        aviso.avisar();

        verify(telegram).enviar("111", "⏰ Quarto: ligado há 16h00\n\nPassou do limite.");
        verify(telegram).enviar("111", "⚠️ Quarto: não desligou às 23:40\n\nConfira o aparelho.");
        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void quedaDeConexaoOuDeLeituraNaoRepeteOAvisoDeLigadoDemais() {
        when(ar.agora()).thenReturn(quarto("cool", false, LIGADO_DEMAIS), quarto("unavailable", false),
                quarto("cool", true), quarto("cool", false, LIGADO_DEMAIS));

        for (int i = 0; i < 4; i++) aviso.avisar();

        verify(telegram, times(1)).enviar(anyString(), anyString());
    }

    @Test
    void ligadoDemaisAvisaDeNovoDepoisDeDesligarELigar() {
        when(ar.agora()).thenReturn(quarto("cool", false, LIGADO_DEMAIS), quarto("off", false),
                quarto("cool", false, LIGADO_DEMAIS));

        for (int i = 0; i < 3; i++) aviso.avisar();

        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void falhaNoEnvioTentaDeNovoNaProximaVolta() {
        when(ar.agora()).thenReturn(com(QUARTO_NO_MAXIMO));
        when(telegram.enviar(anyString(), anyString())).thenReturn(false, true);

        aviso.avisar();
        aviso.avisar();
        aviso.avisar();

        verify(telegram, times(2)).enviar(anyString(), anyString());
    }

    @Test
    void semTelegramConfiguradoNemLeOsAres() {
        when(telegram.disponivel()).thenReturn(false);

        aviso.avisar();

        verifyNoInteractions(ar);
        verify(telegram, never()).enviar(anyString(), anyString());
    }

    @Test
    void semLeiturasOuBancoForaDoArNaoQuebra() {
        when(ar.agora()).thenThrow(new ServicoIndisponivelException("fora do ar", null));

        assertThatCode(aviso::avisar).doesNotThrowAnyException();
        verify(telegram, never()).enviar(anyString(), anyString());
    }
}

package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Aparelho;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.monitor.MonitorProperties;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProgramacaoDoArTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 31, 23, 40, 5);
    private static final String QUARTO = "climate.quarto";
    private static final String SALA = "climate.sala";
    private static final Comando DESLIGAR_QUARTO = desligar(QUARTO);

    private final ProgramacaoDoArRepository repository = mock(ProgramacaoDoArRepository.class);
    private final ArCondicionadoService ar = mock(ArCondicionadoService.class);
    private final ControleDoAr controle = mock(ControleDoAr.class);
    private final ProgramacaoDoAr programacao = programacao(true);

    private ProgramacaoDoAr programacao(boolean habilitado) {
        return new ProgramacaoDoAr(repository, ar, controle,
                new MonitorProperties(habilitado, 90, null, null, null, null, null, null, null),
                Clock.fixed(AGORA.atZone(RelogioConfig.FUSO_DA_CASA).toInstant(), RelogioConfig.FUSO_DA_CASA));
    }

    private static Comando desligar(String aparelho) {
        return new Comando(aparelho, Comando.Acao.DESLIGAR, null, null);
    }

    private static Aparelho noModo(String aparelho, String modo) {
        return new Aparelho(aparelho, aparelho, modo, Esforco.ligado(modo), null, null, null, Esforco.SEM_DADOS, AGORA, false,
                AGORA, false, 0, 0, 0, null, null, null, null, null, null, null);
    }

    private void agora(Aparelho... aparelhos) {
        when(ar.agora()).thenReturn(new Agora(List.of(aparelhos), List.of()));
    }

    private Programacao programadas(Programacao... programacoes) {
        when(repository.todas()).thenReturn(Arrays.asList(programacoes));
        when(repository.confirmarTentativa(any(), any())).thenReturn(true);
        return programacoes[0];
    }

    private static Programacao para(String aparelho, LocalDateTime desligarEm) {
        return new Programacao(aparelho, desligarEm, null, false, null);
    }

    @Test
    void programaContandoDoMinutoAtualEAtravessaAViradaDoAno() {
        agora(noModo(QUARTO, "cool"));

        programacao.desligarEm(QUARTO, 2);

        verify(repository).programar(QUARTO, LocalDateTime.of(2027, 1, 1, 1, 40));
    }

    @Test
    void soAceitaUmaDuasQuatroOuOitoHoras() {
        agora(noModo(QUARTO, "cool"));

        for (int horas : new int[]{1, 2, 4, 8}) {
            assertThatCode(() -> programacao.desligarEm(QUARTO, horas)).doesNotThrowAnyException();
        }
        for (int horas : new int[]{-1, 0, 3, 9}) {
            assertThatThrownBy(() -> programacao.desligarEm(QUARTO, horas)).isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Escolha desligar em 1, 2, 4 ou 8 horas");
        }
    }

    @Test
    void naoProgramaArDesligadoSemConexaoOuDesconhecido() {
        agora(noModo(QUARTO, "off"), noModo(SALA, "unavailable"));

        for (String aparelho : new String[]{QUARTO, SALA, "climate.outro"}) {
            assertThatThrownBy(() -> programacao.desligarEm(aparelho, 1)).isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Só dá para programar com o ar ligado");
        }
        verify(repository, never()).programar(any(), any());
    }

    @Test
    void cancelarNaoDependeDoArEstarLigado() {
        programacao.desligarEm(QUARTO, null);

        verify(repository).programar(QUARTO, null);
        verifyNoInteractions(ar);
    }

    @Test
    void limiteAceitaSoAsOpcoesENuloApaga() {
        for (int horas : new int[]{4, 6, 8, 10, 12, 16, 20}) {
            programacao.limiteLigado(QUARTO, horas);
            verify(repository).definirLimite(QUARTO, horas);
        }
        programacao.limiteLigado(QUARTO, null);
        verify(repository).definirLimite(QUARTO, null);
        for (int horas : new int[]{0, 5, 24}) {
            assertThatThrownBy(() -> programacao.limiteLigado(QUARTO, horas)).isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Escolha um limite de 4, 6, 8, 10, 12, 16 ou 20 horas");
        }
    }

    @Test
    void bancoForaDoArAoProgramarViraServicoIndisponivel() {
        agora(noModo(QUARTO, "cool"));
        doThrow(new DataAccessResourceFailureException("fora")).when(repository).programar(any(), any());

        assertThatThrownBy(() -> programacao.desligarEm(QUARTO, 1)).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void naHoraMarcaATentativaEDesliga() {
        Programacao p = programadas(para(QUARTO, AGORA.withSecond(0)));
        agora(noModo(QUARTO, "cool"));

        programacao.verificar();

        verify(repository).confirmarTentativa(p, AGORA);
        verify(controle).enviar(DESLIGAR_QUARTO);
        verify(repository, never()).esquecer(any());
    }

    @Test
    void tentativaSeguinteTambemConfirmaEDesliga() {
        Programacao p = programadas(new Programacao(QUARTO, AGORA.minusMinutes(3), AGORA.minusMinutes(2), false, null));
        agora(noModo(QUARTO, "cool"));

        programacao.verificar();

        verify(repository).confirmarTentativa(p, AGORA);
        verify(controle).enviar(DESLIGAR_QUARTO);
    }

    @Test
    void programacaoMudadaDepoisDeLerAListaNaoDesligaEOOutroArSegue() {
        Programacao primeiraTentativa = para(QUARTO, AGORA.withSecond(0));
        Programacao tentativaSeguinte = new Programacao(QUARTO, AGORA.minusMinutes(3), AGORA.minusMinutes(2), false, null);
        for (Programacao mudada : List.of(primeiraTentativa, tentativaSeguinte)) {
            programadas(mudada, para(SALA, AGORA.withSecond(0)));
            agora(noModo(QUARTO, "cool"), noModo(SALA, "cool"));
            when(repository.confirmarTentativa(mudada, AGORA)).thenReturn(false);

            programacao.verificar();
        }

        verify(controle, never()).enviar(DESLIGAR_QUARTO);
        verify(controle, org.mockito.Mockito.times(2)).enviar(desligar(SALA));
    }

    @Test
    void comMonitoramentoDesligadoRecusaProgramarMasDeixaCancelar() {
        agora(noModo(QUARTO, "cool"));
        ProgramacaoDoAr semMonitor = programacao(false);

        assertThatThrownBy(() -> semMonitor.desligarEm(QUARTO, 1)).isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage("Desligamento programado fora do ar: o monitoramento está desligado (MONITOR_HABILITADO)");
        verify(repository, never()).programar(any(), any());

        semMonitor.desligarEm(QUARTO, null);
        verify(repository).programar(QUARTO, null);
    }

    @Test
    void antesDaHoraNaoMandaNada() {
        programadas(para(QUARTO, AGORA.plusSeconds(1)));
        agora(noModo(QUARTO, "cool"));

        programacao.verificar();

        verifyNoInteractions(controle);
    }

    @Test
    void arJaDesligadoSoEsqueceAProgramacao() {
        Programacao p = programadas(para(QUARTO, AGORA.plusHours(1)));
        agora(noModo(QUARTO, "off"));

        programacao.verificar();

        verify(repository).esquecer(p);
        verifyNoInteractions(controle);
    }

    @Test
    void depoisDeDezMinutosDesisteSemMandarDeNovo() {
        Programacao p = programadas(new Programacao(QUARTO, AGORA.minusMinutes(11), AGORA.minusMinutes(10), false, null));
        agora(noModo(QUARTO, "cool"));

        programacao.verificar();

        verify(repository).desistir(p);
        verifyNoInteractions(controle);
    }

    @Test
    void falhaEmUmArNaoImpedeOOutro() {
        for (RuntimeException falha : List.of(new ServicoIndisponivelException("fora", null), new RegraDeNegocioException("não"))) {
            programadas(para(QUARTO, AGORA.withSecond(0)), para(SALA, AGORA.withSecond(0)));
            agora(noModo(QUARTO, "cool"), noModo(SALA, "cool"));
            doThrow(falha).when(controle).enviar(DESLIGAR_QUARTO);

            assertThatCode(programacao::verificar).doesNotThrowAnyException();
        }
        verify(controle, org.mockito.Mockito.times(2)).enviar(desligar(SALA));
    }

    @Test
    void semLeiturasAindaDesligaNaHora() {
        programadas(para(QUARTO, AGORA.withSecond(0)));
        when(ar.agora()).thenThrow(new ServicoIndisponivelException("sem leituras", null));

        programacao.verificar();

        verify(controle).enviar(DESLIGAR_QUARTO);
    }

    @Test
    void semDesligamentoProgramadoNemLeOsAres() {
        programadas(new Programacao(QUARTO, null, null, false, 16));

        programacao.verificar();

        verifyNoInteractions(ar, controle);
    }

    @Test
    void bancoForaDoArNaoQuebraAVerificacao() {
        when(repository.todas()).thenThrow(new DataAccessResourceFailureException("fora"));

        assertThatCode(programacao::verificar).doesNotThrowAnyException();
        verifyNoInteractions(controle);
    }

    @Test
    void monitoramentoDesligadoNaoVerifica() {
        programacao(false).verificar();

        verifyNoInteractions(repository, ar, controle);
    }
}

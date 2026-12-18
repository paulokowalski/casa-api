package com.kowalski.casaapi.ventilacao;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.monitor.MonitorProperties;
import com.kowalski.casaapi.ventilacao.VentilacaoResponse.Leitura;
import com.kowalski.casaapi.ventilacao.VentilacaoResponse.Limite;
import com.kowalski.casaapi.ventilacao.VentilacaoResponse.ResumoDia;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VentilacaoServiceTest {

    private static final ZoneId CASA = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-21T17:10:30Z"), CASA);
    private static final LocalDateTime AGORA = LocalDateTime.now(RELOGIO);
    private static final LocalDate HOJE = AGORA.toLocalDate();

    private final VentilacaoRepository repository = mock(VentilacaoRepository.class);
    private final VentilacaoService service = new VentilacaoService(repository,
            new MonitorProperties(true, 30, null, null, null, null, null, null, null), RELOGIO);

    private static Leitura leitura(Double soc, Limite limite) {
        return new Leitura("on", true, true, soc, 40.0, 50.0, limite, null, null);
    }

    @Test
    void registrarArredondaETiraTemperaturasImpossiveis() {
        service.registrar(new Leitura("on", true, true, 45.27, Double.NaN, 151.0, new Limite(60.04, -41.0), null, null));

        ArgumentCaptor<Leitura> gravada = ArgumentCaptor.forClass(Leitura.class);
        verify(repository).gravar(eq(AGORA.withSecond(0)), eq(AGORA), gravada.capture());
        assertThat(gravada.getValue().soc()).isEqualTo(45.3);
        assertThat(gravada.getValue().hds()).isNull();
        assertThat(gravada.getValue().nvme()).isNull();
        assertThat(gravada.getValue().limiteSoc()).isEqualTo(new Limite(60.0, null));
        assertThat(gravada.getValue().limiteHds()).isNull();
    }

    @Test
    void agoraSemNenhumaLeituraAvisaQueOHomeAssistantAindaNaoEnviou() {
        when(repository.ultima()).thenReturn(Optional.empty());

        assertThatThrownBy(service::agora)
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasMessageStartingWith("Nenhuma leitura da ventilação ainda");
    }

    @Test
    void agoraMarcaDesatualizadoDepoisDeTresMinutosSemLeitura() {
        Leitura l = leitura(45.0, null);
        when(repository.porDia(any(), any())).thenReturn(List.of(new ResumoDia(HOJE, 30, 600, 2, 50.0, 40.0, 55.0)));
        when(repository.ultima()).thenReturn(Optional.of(new VentilacaoRepository.Ultima(AGORA.minusMinutes(3),
                AGORA.minusMinutes(3), l)));

        var emDia = service.agora();

        assertThat(emDia.desatualizado()).isFalse();
        assertThat(emDia.minutosLigadaHoje()).isEqualTo(30);
        assertThat(emDia.minutosComDadosHoje()).isEqualTo(600);

        when(repository.ultima()).thenReturn(Optional.of(new VentilacaoRepository.Ultima(AGORA.minusMinutes(4),
                AGORA.minusMinutes(3).minusSeconds(1), l)));
        assertThat(service.agora().desatualizado()).isTrue();
    }

    @Test
    void agoraSemResumoDoDiaContaZero() {
        when(repository.porDia(any(), any())).thenReturn(List.of());
        when(repository.ultima()).thenReturn(Optional.of(new VentilacaoRepository.Ultima(AGORA, AGORA, leitura(45.0, null))));

        var agora = service.agora();

        assertThat(agora.minutosLigadaHoje()).isZero();
        assertThat(agora.minutosComDadosHoje()).isZero();
    }

    @Test
    void diaSemLeiturasDevolveResumoZerado() {
        when(repository.porDia(any(), any())).thenReturn(List.of());
        when(repository.minutos(any(), any())).thenReturn(List.of());

        var dia = service.dia(HOJE);

        assertThat(dia.resumo()).isEqualTo(new ResumoDia(HOJE, 0, 0, 0, null, null, null));
        assertThat(dia.periodos()).isEmpty();
        assertThat(dia.pontos()).isEmpty();
    }

    @Test
    void diasAteUmAnoEmOrdem() {
        when(repository.porDia(any(), any())).thenReturn(List.of());

        assertThat(service.dias(HOJE, HOJE.plusDays(365))).isEmpty();
        assertThatThrownBy(() -> service.dias(HOJE, HOJE.plusDays(366)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Consulte no máximo 366 dias por vez");
        assertThatThrownBy(() -> service.dias(HOJE, HOJE.minusDays(1)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A data inicial deve ser anterior ou igual à final");
        verify(repository).porDia(HOJE.atStartOfDay(), HOJE.plusDays(366).atStartOfDay());
    }

    @Test
    void limpezaApagaOQuePassouDaRetencaoESobreviveAoBancoFora() {
        service.limparAntigas();
        verify(repository).apagarAntesDe(HOJE.minusDays(30).atStartOfDay());

        doThrow(new DataAccessResourceFailureException("fora")).when(repository).apagarAntesDe(any());
        service.limparAntigas();
    }

    @Test
    void limpezaDesligadaNaoMexeNoBanco() {
        var desligado = new VentilacaoService(repository,
                new MonitorProperties(false, 30, null, null, null, null, null, null, null), RELOGIO);

        desligado.limparAntigas();

        verify(repository, never()).apagarAntesDe(any());
    }
}

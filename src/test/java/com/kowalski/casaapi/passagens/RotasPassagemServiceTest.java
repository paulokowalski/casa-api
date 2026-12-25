package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.passagens.RotaPassagemInput.Data;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.kowalski.casaapi.passagens.RotasDeTeste.HOJE;
import static com.kowalski.casaapi.passagens.RotasDeTeste.comIdas;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RotasPassagemServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final RotaPassagemRepository repository = mock(RotaPassagemRepository.class);
    private final RotasPassagemService service = new RotasPassagemService(repository,
            Clock.fixed(HOJE.atTime(12, 0).atZone(FUSO).toInstant(), FUSO));

    private static RotaPassagemInput rota(String nome) {
        return rota(nome, LocalDate.of(2027, 9, 1), 1);
    }

    private static RotaPassagemInput rota(String nome, LocalDate ida, Integer adultos) {
        return new RotaPassagemInput(nome, null, List.of("FOR"), List.of("GRU"),
                List.of(new Data(ida, null)), null, 1000, 1, null, adultos, null, null, null);
    }

    private void gravada(String nome) {
        when(repository.configurada(7L)).thenReturn(Optional.of(ConfiguracaoDaRota.validar(rota(nome))));
        when(repository.buscar(7L)).thenReturn(Map.of());
    }

    @Test
    void nomeRepetidoNaoGrava() {
        when(repository.existe("Viagem", null)).thenReturn(true);

        assertThatThrownBy(() -> service.criar(rota("Viagem")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Já existe uma rota chamada \"Viagem\"");
        verify(repository, never()).inserir(any());
    }

    @Test
    void renomearLevaOHistoricoJunto() {
        gravada("Antiga");

        service.atualizar(7L, rota("Nova"));

        verify(repository).atualizar(eq(7L), any());
        verify(repository).renomearHistorico("Antiga", "Nova");
        verify(repository).renomearCompras(7L, "Nova");
    }

    @Test
    void manterONomeNaoMexeNoHistorico() {
        gravada("Viagem");

        service.atualizar(7L, rota("Viagem"));

        verify(repository, never()).renomearHistorico(any(), any());
        verify(repository, never()).renomearCompras(anyLong(), any());
    }

    @Test
    void removerSoApagaOHistoricoQuandoPedido() {
        gravada("Viagem");

        service.remover(7L, false);
        verify(repository, never()).apagarHistorico(any());

        service.remover(7L, true);
        verify(repository).apagarHistorico("Viagem");
        verify(repository, times(2)).remover(7L);
    }

    @Test
    void rotaInexistenteDa404() {
        when(repository.configurada(anyLong())).thenReturn(Optional.empty());

        for (ThrowingCallable acao : List.<ThrowingCallable>of(() -> service.remover(99L, true),
                () -> service.atualizar(99L, rota("Viagem")), () -> service.definirAtiva(99L, false))) {
            assertThatThrownBy(acao).isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Rota 99 não encontrada");
        }
    }

    @Test
    void criarComIdaHojeERecusado() {
        assertThatThrownBy(() -> service.criar(rota("Viagem", HOJE, 1)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A ida precisa ser depois de hoje");
        verify(repository, never()).inserir(any());
    }

    @Test
    void editarAceitaADataPassadaQueJaEstavaNaRota() {
        when(repository.configurada(7L)).thenReturn(Optional.of(ConfiguracaoDaRota.validar(rota("Viagem", HOJE.minusDays(2), 1))));

        service.atualizar(7L, rota("Viagem", HOJE.minusDays(2), 1));
        verify(repository).atualizar(eq(7L), any());

        assertThatThrownBy(() -> service.atualizar(7L, rota("Viagem", HOJE.minusDays(1), 1)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A ida precisa ser depois de hoje");
        verify(repository, times(1)).atualizar(eq(7L), any());
    }

    @Test
    void mudarOsPassageirosRecomecaAContaEMudarONomeNao() {
        gravada("Viagem");

        service.atualizar(7L, rota("Outro nome"));
        verify(repository, never()).recomecarPrecos(anyLong());

        service.atualizar(7L, rota("Viagem", LocalDate.of(2027, 9, 1), 2));
        verify(repository).recomecarPrecos(7L);
    }

    @Test
    void pausarNaoConfereAsDatasERetomarExigeDataFutura() {
        when(repository.configurada(7L)).thenReturn(Optional.of(comIdas(HOJE)));

        service.definirAtiva(7L, false);
        verify(repository).definirAtiva(7L, false);
        assertThatThrownBy(() -> service.definirAtiva(7L, true)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Todas as datas desta rota já passaram: edite as datas");
        verify(repository, never()).definirAtiva(7L, true);

        when(repository.configurada(7L)).thenReturn(Optional.of(comIdas(HOJE.minusDays(4), HOJE.plusDays(1))));
        service.definirAtiva(7L, true);
        verify(repository).definirAtiva(7L, true);
    }
}

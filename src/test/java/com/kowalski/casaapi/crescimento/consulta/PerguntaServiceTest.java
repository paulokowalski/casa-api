package com.kowalski.casaapi.crescimento.consulta;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.PerguntaInput;
import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.PerguntaResponse;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PerguntaServiceTest {

    static final Instant AGORA = Instant.parse("2026-12-23T15:00:00Z");
    final PerguntaDaConsultaRepository perguntas = mock(PerguntaDaConsultaRepository.class);
    final CriancaService criancas = mock(CriancaService.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final PerguntaService service = new PerguntaService(perguntas, criancas, acesso, Clock.fixed(AGORA, ZoneOffset.UTC));
    final UUID criancaId = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(acesso.usuarioId()).thenReturn(7L);
        when(perguntas.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    PerguntaDaConsulta existente(String texto) {
        PerguntaDaConsulta p = PerguntaDaConsulta.nova(criancaId, 7L, AGORA);
        p.escrever(texto, false);
        com(p, "id", UUID.randomUUID());
        when(perguntas.findById(p.getId())).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void listaNaOrdemEmQueForamEscritas() {
        List<PerguntaDaConsulta> duas = List.of(existente("Pode viajar?"), existente("E a tosse?"));
        when(perguntas.findByCriancaIdOrderByCriadoEm(criancaId)).thenReturn(duas);

        assertThat(service.listar(criancaId)).extracting(PerguntaResponse::texto).containsExactly("Pode viajar?", "E a tosse?");
        verify(criancas).carregar(criancaId, false);
    }

    @Test
    void criaAbertaComQuemEscreveu() {
        PerguntaResponse r = service.criar(criancaId, new PerguntaInput("Pode viajar?", false));

        ArgumentCaptor<PerguntaDaConsulta> salva = ArgumentCaptor.forClass(PerguntaDaConsulta.class);
        verify(perguntas).save(salva.capture());
        assertThat(salva.getValue().getCriancaId()).isEqualTo(criancaId);
        assertThat(salva.getValue().getCriadoPor()).isEqualTo(7L);
        assertThat(salva.getValue().getCriadoEm()).isEqualTo(AGORA);
        assertThat(r.texto()).isEqualTo("Pode viajar?");
        assertThat(r.feita()).isFalse();
    }

    @Test
    void marcaComoFeitaEVolta() {
        PerguntaDaConsulta p = existente("Pode viajar?");

        assertThat(service.alterar(criancaId, p.getId(), new PerguntaInput("Pode viajar?", true)).feita()).isTrue();
        assertThat(service.alterar(criancaId, p.getId(), new PerguntaInput("Pode ir à praia?", false)).texto())
                .isEqualTo("Pode ir à praia?");
        assertThat(p.isFeita()).isFalse();
    }

    @Test
    void excluiAPergunta() {
        PerguntaDaConsulta p = existente("Pode viajar?");

        service.excluir(criancaId, p.getId());

        verify(perguntas).delete(p);
    }

    @Test
    void perguntaDeOutraCriancaNaoEEncontrada() {
        PerguntaDaConsulta p = existente("Pode viajar?");
        UUID outra = UUID.randomUUID();

        assertThatThrownBy(() -> service.excluir(outra, p.getId()))
                .isInstanceOf(NaoEncontradoException.class).hasMessage("Pergunta não encontrada");
        assertThatThrownBy(() -> service.alterar(outra, p.getId(), new PerguntaInput("x", true)))
                .isInstanceOf(NaoEncontradoException.class);
        verify(perguntas, never()).delete(any());
    }

    @Test
    void quemSoPodeVerNaoAlteraNada() {
        PerguntaDaConsulta p = existente("Pode viajar?");
        when(criancas.carregar(criancaId, true)).thenThrow(new SemPermissaoException("Só os responsáveis"));

        assertThatThrownBy(() -> service.criar(criancaId, new PerguntaInput("x", false))).isInstanceOf(SemPermissaoException.class);
        assertThatThrownBy(() -> service.alterar(criancaId, p.getId(), new PerguntaInput("x", true)))
                .isInstanceOf(SemPermissaoException.class);
        assertThatThrownBy(() -> service.excluir(criancaId, p.getId())).isInstanceOf(SemPermissaoException.class);
        verify(perguntas, never()).save(any());
        verify(perguntas, never()).delete(any());
        assertThat(p.isFeita()).isFalse();
    }
}

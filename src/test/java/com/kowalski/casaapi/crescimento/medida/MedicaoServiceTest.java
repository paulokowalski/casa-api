package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.support.RelogioQueAvanca;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaMarcadaRepository;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.medida.MedidaDtos.MedicaoInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MedicaoServiceTest {

    static final LocalDate HOJE = LocalDate.of(2026, 11, 23);
    static final LocalDate NASCIMENTO = LocalDate.of(2026, 5, 1);

    final MedicaoRepository medicoes = mock(MedicaoRepository.class);
    final CriancaService criancas = mock(CriancaService.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final AvaliacaoCrescimento avaliacao = mock(AvaliacaoCrescimento.class);
    final ConsultaMarcadaRepository consultas = mock(ConsultaMarcadaRepository.class);
    final Clock relogio = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    final MedicaoService service = new MedicaoService(medicoes, criancas, acesso, avaliacao, relogio, consultas);

    final UUID criancaId = UUID.randomUUID();
    final Crianca crianca = nova(Crianca.class);

    @BeforeEach
    void preparar() {
        com(crianca, "id", criancaId);
        com(crianca, "nascimento", NASCIMENTO);
        when(criancas.carregar(criancaId, true)).thenReturn(crianca);
        when(acesso.usuarioId()).thenReturn(7L);
        when(medicoes.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    static MedicaoInput medida(LocalDate data, Double peso, Double comprimento, Double perimetro, String obs) {
        return new MedicaoInput(data, peso, comprimento, perimetro, obs);
    }

    private Medicao gravada() {
        ArgumentCaptor<Medicao> salva = ArgumentCaptor.forClass(Medicao.class);
        verify(medicoes).save(salva.capture());
        return salva.getValue();
    }

    @Test
    void criaComQuemRegistrouEObservacaoLimpa() {
        service.criar(criancaId, medida(HOJE, 7.35, 66.5, null, "  depois da mamada  "));

        Medicao m = gravada();
        assertThat(m.getCriancaId()).isEqualTo(criancaId);
        assertThat(m.getCriadoPor()).isEqualTo(7L);
        assertThat(m.getPesoKg()).isEqualTo(7.35);
        assertThat(m.getPerimetroCm()).isNull();
        assertThat(m.getObservacao()).isEqualTo("depois da mamada");
    }

    @Test
    void observacaoSoComEspacosFicaVazia() {
        service.criar(criancaId, medida(HOJE, 7.35, null, null, "   "));
        assertThat(gravada().getObservacao()).isNull();
    }

    @Test
    void recusaDataAntesDoNascimento() {
        assertThatThrownBy(() -> service.criar(criancaId, medida(NASCIMENTO.minusDays(1), 3.0, null, null, null)))
                .hasMessage("A data é anterior ao nascimento");
        verify(medicoes, never()).save(any());
    }

    @Test
    void aceitaODiaDoNascimentoEHoje() {
        service.criar(criancaId, medida(NASCIMENTO, 3.2, null, null, null));
        service.criar(criancaId, medida(HOJE, 7.0, null, null, null));
        verify(medicoes, times(2)).save(any());
    }

    @Test
    void exigePeloMenosUmaMedida() {
        assertThatThrownBy(() -> service.criar(criancaId, medida(HOJE, null, null, null, "só nota")))
                .hasMessage("Informe pelo menos uma medida");
    }


    @Test
    void aceitaOsLimitesDasFaixas() {
        service.criar(criancaId, medida(HOJE, 0.3, 20.0, 18.0, null));
        service.criar(criancaId, medida(HOJE, 80.0, 200.0, 65.0, null));
        verify(medicoes, times(2)).save(any());
    }


    @Test
    void naoAtualizaNemExcluiMedicaoDeOutraCrianca() {
        Medicao deOutra = new Medicao();
        com(deOutra, "criancaId", UUID.randomUUID());
        UUID id = UUID.randomUUID();
        when(medicoes.findById(id)).thenReturn(Optional.of(deOutra));

        assertThatThrownBy(() -> service.atualizar(criancaId, id, medida(HOJE, 7.0, null, null, null)))
                .isInstanceOf(NaoEncontradoException.class);
        assertThatThrownBy(() -> service.excluir(criancaId, id)).isInstanceOf(NaoEncontradoException.class);
        verify(medicoes, never()).save(any());
        verify(medicoes, never()).delete(any());
    }

    @Test
    void registroSemMedidasApagaAMedicaoQueTinha() {
        Medicao existente = new Medicao();
        com(existente, "criancaId", criancaId);
        UUID id = UUID.randomUUID();
        when(medicoes.findById(id)).thenReturn(Optional.of(existente));

        assertThat(service.gravarDoRegistro(crianca, id, HOJE, null, null, null)).isEmpty();
        verify(medicoes).delete(existente);
        verify(medicoes, never()).save(any());
    }

    @Test
    void registroComMedidasCriaOuAtualizaSoDaMesmaCrianca() {
        Medicao deOutra = new Medicao();
        com(deOutra, "criancaId", UUID.randomUUID());
        UUID id = UUID.randomUUID();
        when(medicoes.findById(id)).thenReturn(Optional.of(deOutra));

        Medicao nova = service.gravarDoRegistro(crianca, id, HOJE, 7.1, null, null).orElseThrow();

        assertThat(nova).isNotSameAs(deOutra);
        assertThat(nova.getCriancaId()).isEqualTo(criancaId);
        assertThat(nova.getCriadoPor()).isEqualTo(7L);
        assertThat(deOutra.getPesoKg()).isNull();
    }

    @Test
    void registroAtualizaMantendoAObservacao() {
        Medicao existente = new Medicao();
        com(existente, "criancaId", criancaId);
        com(existente, "observacao", "pesado na farmácia");
        UUID id = UUID.randomUUID();
        when(medicoes.findById(id)).thenReturn(Optional.of(existente));

        Medicao m = service.gravarDoRegistro(crianca, id, HOJE, 7.4, 67.0, null).orElseThrow();

        assertThat(m).isSameAs(existente);
        assertThat(m.getPesoKg()).isEqualTo(7.4);
        assertThat(m.getObservacao()).isEqualTo("pesado na farmácia");
    }

    @Test
    void listaDaMaisNovaParaAMaisAntiga() {
        when(criancas.carregar(criancaId, false)).thenReturn(crianca);
        Medicao antiga = Medicao.nova(criancaId, 7L, Instant.parse("2026-11-01T10:00:00Z"));
        antiga.registrar(LocalDate.of(2026, 11, 1), 6.0, null, null, null, Instant.parse("2026-11-01T10:00:00Z"));
        Medicao mesmoDiaPrimeiro = Medicao.nova(criancaId, 7L, Instant.parse("2026-11-20T08:00:00Z"));
        mesmoDiaPrimeiro.registrar(LocalDate.of(2026, 11, 20), 6.5, null, null, null, Instant.parse("2026-11-20T08:00:00Z"));
        Medicao mesmoDiaDepois = Medicao.nova(criancaId, 7L, Instant.parse("2026-11-20T18:00:00Z"));
        mesmoDiaDepois.registrar(LocalDate.of(2026, 11, 20), 6.6, null, null, null, Instant.parse("2026-11-20T18:00:00Z"));
        when(medicoes.findByCriancaIdOrderByDataAscCriadoEmAsc(criancaId))
                .thenReturn(java.util.List.of(antiga, mesmoDiaPrimeiro, mesmoDiaDepois));
        when(avaliacao.resposta(any(), any())).thenAnswer(i -> {
            Medicao m = i.getArgument(1);
            return new MedidaDtos.MedicaoResponse(null, m.getData(), 0, null,
                    new MedidaDtos.MedidaAvaliada(m.getPesoKg(), null, null, null), null, null, null, null, null);
        });

        assertThat(service.listar(criancaId)).extracting(r -> r.peso().valor()).containsExactly(6.6, 6.5, 6.0);
    }

    @Test
    void atualizarMarcaAHoraDaAlteracao() {
        Medicao existente = Medicao.nova(criancaId, 7L, Instant.parse("2026-11-01T10:00:00Z"));
        UUID id = UUID.randomUUID();
        when(medicoes.findById(id)).thenReturn(Optional.of(existente));

        service.atualizar(criancaId, id, medida(HOJE, 7.0, null, null, null));

        assertThat(gravada().getAtualizadoEm()).isEqualTo(relogio.instant());
        assertThat(existente.getCriadoEm()).isEqualTo(Instant.parse("2026-11-01T10:00:00Z"));
    }

    @Test
    void medicaoNovaNasceComAAlteracaoIgualACriacao() {
        var comRelogioQueAvanca = new MedicaoService(medicoes, criancas, acesso, avaliacao,
                new RelogioQueAvanca(Instant.parse("2026-11-23T15:00:00Z")), consultas);

        comRelogioQueAvanca.criar(criancaId, medida(HOJE, 7.35, null, null, null));

        Medicao m = gravada();
        assertThat(m.getAtualizadoEm()).isEqualTo(m.getCriadoEm());
    }

    @Test
    void medicaoNovaDoDiarioNasceComAAlteracaoIgualACriacao() {
        var comRelogioQueAvanca = new MedicaoService(medicoes, criancas, acesso, avaliacao,
                new RelogioQueAvanca(Instant.parse("2026-11-23T15:00:00Z")), consultas);

        comRelogioQueAvanca.gravarDoRegistro(crianca, null, HOJE, 7.35, null, null);

        Medicao m = gravada();
        assertThat(m.getAtualizadoEm()).isEqualTo(m.getCriadoEm());
    }
}

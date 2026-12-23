package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoDoCarro;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoResponse;
import com.kowalski.casaapi.veiculo.CuidadoDtos.ProximaVezInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CuidadoServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 23);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Instant AGORA = HOJE.atTime(23, 30).atZone(FUSO).toInstant();
    private static final UUID CARRO = UUID.randomUUID();
    private static final UUID OUTRO_CARRO = UUID.randomUUID();

    private final VeiculoRepository veiculos = mock(VeiculoRepository.class);
    private final CuidadoRepository cuidados = mock(CuidadoRepository.class);
    private final RegistroDeQuilometragemRepository registros = mock(RegistroDeQuilometragemRepository.class);
    private final CuidadoService service = new CuidadoService(veiculos, cuidados, registros, Clock.fixed(AGORA, FUSO));

    @BeforeEach
    void carroExiste() {
        when(veiculos.existsById(CARRO)).thenReturn(true);
    }

    private static Cuidado cuidado(UUID carro, TipoDeCuidado tipo, String nome, LocalDate data, Integer km) {
        return com(Cuidado.novo(carro, new CuidadoInput(tipo, nome, data, km), AGORA), "id", UUID.randomUUID());
    }

    private static RegistroDeQuilometragem registro(UUID carro, LocalDate data, int km) {
        return com(RegistroDeQuilometragem.novo(carro, data, km, AGORA), "id", UUID.randomUUID());
    }

    private void quilometragens(RegistroDeQuilometragem... lista) {
        when(registros.findAllByVeiculoIdInOrderByCriadoEmAsc(any())).thenReturn(List.of(lista));
    }

    @Test
    void cadaCarroFicaComOsSeusCuidadosNaOrdemEmQueVencem() {
        var carros = List.of(CARRO, OUTRO_CARRO);
        when(cuidados.findAllByVeiculoIdIn(carros)).thenReturn(List.of(
                cuidado(CARRO, TipoDeCuidado.SEGURO, null, HOJE.plusDays(90), null),
                cuidado(OUTRO_CARRO, TipoDeCuidado.LICENCIAMENTO, null, HOJE.plusDays(5), null),
                cuidado(CARRO, TipoDeCuidado.REVISAO, null, HOJE.plusDays(200), 45_600),
                cuidado(CARRO, TipoDeCuidado.IPVA, null, HOJE.plusDays(18), null)));
        quilometragens(registro(CARRO, HOJE.minusDays(100), 44_000), registro(CARRO, HOJE, 45_000));

        var acompanhamentos = service.dos(carros);

        assertThat(acompanhamentos.get(CARRO).cuidados()).extracting(CuidadoResponse::titulo)
                .containsExactly("IPVA", "Revisão", "Seguro");
        assertThat(acompanhamentos.get(CARRO).cuidados().get(1)).satisfies(revisao -> {
            assertThat(revisao.previsaoPorKm()).isEqualTo(HOJE.plusDays(60));
            assertThat(revisao.situacao()).isEqualTo(SituacaoDoCuidado.PROXIMO);
        });
        assertThat(acompanhamentos.get(OUTRO_CARRO).cuidados()).extracting(CuidadoResponse::titulo)
                .containsExactly("Licenciamento");
        assertThat(acompanhamentos.get(OUTRO_CARRO).quilometragem()).isNull();
    }

    @Test
    void semProximaVezFicaNoFimDaLista() {
        var feito = cuidado(CARRO, TipoDeCuidado.IPVA, null, HOJE, null);
        feito.concluir(new ProximaVezInput(null, null), HOJE, new Quilometragem(List.of()), AGORA);
        when(cuidados.findAllByVeiculoIdIn(any())).thenReturn(List.of(
                feito, cuidado(CARRO, TipoDeCuidado.SEGURO, null, HOJE.plusDays(90), null)));

        assertThat(service.dos(List.of(CARRO)).get(CARRO).cuidados()).extracting(CuidadoResponse::titulo)
                .containsExactly("Seguro", "IPVA");
    }

    @Test
    void quilometragemMostraOUltimoRegistroEAMediaPorMes() {
        var ultimo = registro(CARRO, HOJE, 45_000);
        quilometragens(registro(CARRO, HOJE.minusDays(100), 41_000), ultimo);

        assertThat(service.dos(List.of(CARRO)).get(CARRO).quilometragem())
                .isEqualTo(new QuilometragemResponse(ultimo.getId(), 45_000, HOJE, 1_200));
    }

    @Test
    void quilometragemDaFichaAntigaNaoTemDataNemMedia() {
        var antigo = registro(CARRO, null, 45_000);
        quilometragens(antigo);

        assertThat(service.dos(List.of(CARRO)).get(CARRO).quilometragem())
                .isEqualTo(new QuilometragemResponse(antigo.getId(), 45_000, null, null));
    }

    @Test
    void adicionarGuardaOCuidadoNoCarro() {
        service.adicionar(CARRO, new CuidadoInput(TipoDeCuidado.IPVA, null, HOJE.plusDays(10), null));

        var gravado = ArgumentCaptor.forClass(Cuidado.class);
        verify(cuidados).save(gravado.capture());
        assertThat(gravado.getValue().getVeiculoId()).isEqualTo(CARRO);
        assertThat(gravado.getValue().getProximaData()).isEqualTo(HOJE.plusDays(10));
    }

    @Test
    void adicionarEmCarroQueNaoExisteE404() {
        assertThatThrownBy(() -> service.adicionar(OUTRO_CARRO, new CuidadoInput(TipoDeCuidado.IPVA, null, HOJE, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Carro " + OUTRO_CARRO + " não encontrado");
        verify(cuidados, never()).save(any());
    }

    @Test
    void alterarTrocaOsDados() {
        var ipva = cuidado(CARRO, TipoDeCuidado.IPVA, null, HOJE, null);
        when(cuidados.findByIdAndVeiculoId(ipva.getId(), CARRO)).thenReturn(Optional.of(ipva));

        service.alterar(CARRO, ipva.getId(), new CuidadoInput(TipoDeCuidado.OUTRO, "Pneus", HOJE.plusDays(3), null));

        assertThat(ipva.titulo()).isEqualTo("Pneus");
        assertThat(ipva.getProximaData()).isEqualTo(HOJE.plusDays(3));
    }

    @Test
    void concluirUsaODiaDaCasaEAQuilometragemAtual() {
        var revisao = cuidado(CARRO, TipoDeCuidado.REVISAO, null, null, 45_000);
        when(cuidados.findByIdAndVeiculoId(revisao.getId(), CARRO)).thenReturn(Optional.of(revisao));
        quilometragens(registro(CARRO, HOJE, 45_000));

        assertThatThrownBy(() -> service.concluir(CARRO, revisao.getId(), new ProximaVezInput(null, 45_000)))
                .isInstanceOf(RegraDeNegocioException.class);
        service.concluir(CARRO, revisao.getId(), new ProximaVezInput(HOJE.plusYears(1), 55_000));

        assertThat(revisao.getFeitoEm()).isEqualTo(HOJE);
        assertThat(revisao.getProximaKm()).isEqualTo(55_000);
    }

    @Test
    void removerTiraOCuidado() {
        var ipva = cuidado(CARRO, TipoDeCuidado.IPVA, null, HOJE, null);
        when(cuidados.findByIdAndVeiculoId(ipva.getId(), CARRO)).thenReturn(Optional.of(ipva));

        service.remover(CARRO, ipva.getId());

        verify(cuidados).delete(ipva);
    }

    @Test
    void cuidadoDeOutroCarroE404() {
        var id = UUID.randomUUID();

        assertThatThrownBy(() -> service.remover(CARRO, id))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Cuidado " + id + " não encontrado");
        assertThatThrownBy(() -> service.concluir(CARRO, id, new ProximaVezInput(null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.alterar(CARRO, id, new CuidadoInput(TipoDeCuidado.IPVA, null, HOJE, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void registrarQuilometragemGuardaComODiaDaCasa() {
        quilometragens(registro(CARRO, HOJE.minusDays(40), 44_000));

        service.registrarQuilometragem(CARRO, 45_000);

        var gravado = ArgumentCaptor.forClass(RegistroDeQuilometragem.class);
        verify(registros).save(gravado.capture());
        assertThat(gravado.getValue().getVeiculoId()).isEqualTo(CARRO);
        assertThat(gravado.getValue().getKm()).isEqualTo(45_000);
        assertThat(gravado.getValue().getData()).isEqualTo(HOJE);
    }

    @Test
    void quilometragemMenorQueAUltimaNaoEGravada() {
        quilometragens(registro(CARRO, HOJE.minusDays(40), 45_000));

        assertThatThrownBy(() -> service.registrarQuilometragem(CARRO, 44_999))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("45.000 km");
        verify(registros, never()).save(any());
    }

    @Test
    void quilometragemDeCarroQueNaoExisteE404() {
        assertThatThrownBy(() -> service.registrarQuilometragem(OUTRO_CARRO, 10))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(registros, never()).save(any());
    }

    @Test
    void soOUltimoRegistroPodeSerApagado() {
        var antigo = registro(CARRO, HOJE.minusDays(40), 44_000);
        var ultimo = registro(CARRO, HOJE, 45_000);
        quilometragens(antigo, ultimo);

        assertThatThrownBy(() -> service.apagarQuilometragem(CARRO, antigo.getId()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Só a última quilometragem registrada pode ser apagada");
        verify(registros, never()).delete(any());

        service.apagarQuilometragem(CARRO, ultimo.getId());
        verify(registros).delete(ultimo);
    }

    @Test
    void apagarQuilometragemQueNaoExisteE404() {
        var id = UUID.randomUUID();
        quilometragens();

        assertThatThrownBy(() -> service.apagarQuilometragem(CARRO, id))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Quilometragem " + id + " não encontrada");
    }

    @Test
    void emAbertoTrazONomeDoCarroESoOQueTemProximaVez() {
        var carro = com(Veiculo.novo(VeiculoTest.entrada("Carro da família", null), VeiculoTest.AMAROK, AGORA), "id", CARRO);
        when(veiculos.findAll()).thenReturn(List.of(carro));
        var ipva = cuidado(CARRO, TipoDeCuidado.IPVA, null, HOJE.plusDays(18), null);
        var revisao = cuidado(CARRO, TipoDeCuidado.REVISAO, null, null, 45_800);
        var semProxima = cuidado(CARRO, TipoDeCuidado.SEGURO, null, HOJE, null);
        semProxima.concluir(new ProximaVezInput(null, null), HOJE, new Quilometragem(List.of()), AGORA);
        when(cuidados.findAll()).thenReturn(List.of(ipva, revisao, semProxima));
        quilometragens(registro(CARRO, HOJE, 45_000));

        assertThat(service.emAberto()).containsExactly(
                new CuidadoDoCarro(ipva.getId(), "Carro da família", "IPVA", HOJE.plusDays(18), null,
                        SituacaoDoCuidado.SEM_PROXIMA),
                new CuidadoDoCarro(revisao.getId(), "Carro da família", "Revisão", null, 45_800,
                        SituacaoDoCuidado.PROXIMO));
    }
}

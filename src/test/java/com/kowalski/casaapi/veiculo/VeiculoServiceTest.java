package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.carro.CarroService;
import com.kowalski.casaapi.carro.ValorFipeDoMes;
import com.kowalski.casaapi.carro.ValorRegistrado;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.veiculo.CuidadoDtos.Acompanhamento;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoResponse;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemResponse;
import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.FichaTecnica;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.veiculo.VeiculoTest.AGORA;
import static com.kowalski.casaapi.veiculo.VeiculoTest.AMAROK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VeiculoServiceTest {

    private final VeiculoRepository veiculos = mock(VeiculoRepository.class);
    private final CarroService carros = mock(CarroService.class);
    private final TabelaFipe tabelaFipe = mock(TabelaFipe.class);
    private final CuidadoService cuidados = mock(CuidadoService.class);
    private final VeiculoService service =
            new VeiculoService(veiculos, carros, tabelaFipe, cuidados, Clock.fixed(AGORA, ZoneOffset.UTC));

    private static final UUID ID = UUID.randomUUID();
    private static final VeiculoInput AMAROK_DA_CASA = new VeiculoInput("Amarok", "005329-5", "2011-3", null);
    private static final Acompanhamento SEM_CUIDADOS = new Acompanhamento(null, List.of());

    @BeforeEach
    void salvarDaOIdESemCuidadosPorPadrao() {
        when(veiculos.saveAndFlush(any())).thenAnswer(i -> com(i.getArgument(0), "id", ID));
        when(cuidados.dos(any())).thenReturn(Map.of(ID, SEM_CUIDADOS));
        when(cuidados.quilometragemDo(ID)).thenReturn(new Quilometragem(List.of()));
    }

    private static VeiculoInput comQuilometragem(Integer km) {
        return new VeiculoInput("Amarok", "005329-5", "2011-3",
                new FichaTecnica(null, null, null, null, null, null, null, km, null, null));
    }

    private void carroCadastradoCom(int km) {
        when(veiculos.findById(ID)).thenReturn(Optional.of(Veiculo.novo(AMAROK_DA_CASA, AMAROK, AGORA)));
        when(cuidados.quilometragemDo(ID))
                .thenReturn(new Quilometragem(List.of(RegistroDeQuilometragem.novo(ID, null, km, AGORA))));
    }

    @Test
    void aQuilometragemDoCadastroViraOPrimeiroRegistro() {
        when(tabelaFipe.consultar("005329-5", "2011-3")).thenReturn(AMAROK);

        service.criar(comQuilometragem(45_000));

        verify(cuidados).registrarQuilometragem(ID, 45_000);
    }

    @Test
    void cadastroSemQuilometragemNaoRegistraNada() {
        when(tabelaFipe.consultar("005329-5", "2011-3")).thenReturn(AMAROK);

        service.criar(AMAROK_DA_CASA);

        verify(cuidados, never()).registrarQuilometragem(any(), anyInt());
    }

    @Test
    void fichaComQuilometragemNovaRegistra() {
        carroCadastradoCom(45_000);

        service.atualizar(ID, comQuilometragem(46_000));

        verify(cuidados).registrarQuilometragem(ID, 46_000);
    }

    @Test
    void fichaComAMesmaQuilometragemOuSemElaNaoRegistra() {
        carroCadastradoCom(45_000);

        service.atualizar(ID, comQuilometragem(45_000));
        service.atualizar(ID, comQuilometragem(null));
        service.atualizar(ID, AMAROK_DA_CASA);

        verify(cuidados, never()).registrarQuilometragem(any(), anyInt());
    }

    @Test
    void fichaComQuilometragemMenorERecusadaAntesDeGravar() {
        carroCadastradoCom(45_000);

        assertThatThrownBy(() -> service.atualizar(ID, comQuilometragem(44_000)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("45.000 km");
        verify(veiculos, never()).saveAndFlush(any());
    }

    @Test
    void aRespostaTrazOsCuidadosEAUltimaQuilometragemNaFicha() {
        carroCadastradoCom(45_000);
        var quilometragem = new QuilometragemResponse(UUID.randomUUID(), 45_000, null, null);
        var ipva = new CuidadoResponse(UUID.randomUUID(), TipoDeCuidado.IPVA, null, "IPVA", LocalDate.of(2027, 1, 10), null,
                null, null, SituacaoDoCuidado.PROXIMO, List.of());
        when(cuidados.dos(List.of(ID))).thenReturn(Map.of(ID, new Acompanhamento(quilometragem, List.of(ipva))));

        var resposta = service.atualizar(ID, AMAROK_DA_CASA);

        assertThat(resposta.quilometragem()).isEqualTo(quilometragem);
        assertThat(resposta.ficha().quilometragem()).isEqualTo(45_000);
        assertThat(resposta.cuidados()).containsExactly(ipva);
    }

    @Test
    void cadastrarConsultaAFipeGuardaERegistraOValorDoMes() {
        when(tabelaFipe.consultar("005329-5", "2011-3")).thenReturn(AMAROK);
        when(carros.historicoDos(List.of("005329-5"))).thenReturn(List.of(
                new ValorRegistrado("005329-5", "2011-3", "2011", "11/2026", new BigDecimal("59777.00"))));

        var resposta = service.criar(AMAROK_DA_CASA);

        verify(carros).registrar(new ValorFipeDoMes("005329-5", "2011-3", "11/2026", "Diesel", "VW - VolksWagen", "AMAROK CD2.0",
                "2011", new BigDecimal("59777.00")));
        assertThat(resposta.marca()).isEqualTo("VW - VolksWagen");
        assertThat(resposta.valorAtual()).isEqualByComparingTo("59777.00");
        assertThat(resposta.mesReferencia()).isEqualTo("11/2026");
    }

    @Test
    void carroJaCadastradoNemConsultaAFipe() {
        when(veiculos.existsByCodigoFipe("005329-5")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(AMAROK_DA_CASA))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("já está cadastrado");
        verify(tabelaFipe, never()).consultar(anyString(), anyString());
    }

    @Test
    void cadastroDuplicadoAoMesmoTempoViraErroDeDados() {
        when(tabelaFipe.consultar("005329-5", "2011-3")).thenReturn(AMAROK);
        doThrow(new DataIntegrityViolationException("ux_veiculo_codigo_fipe")).when(veiculos).saveAndFlush(any());

        assertThatThrownBy(() -> service.criar(AMAROK_DA_CASA)).isInstanceOf(RegraDeNegocioException.class);
        verify(carros, never()).registrar(any());
    }

    @Test
    void alterarSoAFichaNaoConsultaAFipe() {
        when(veiculos.findById(ID)).thenReturn(Optional.of(Veiculo.novo(AMAROK_DA_CASA, AMAROK, AGORA)));

        var resposta = service.atualizar(ID,new VeiculoInput("Amarok preta", "005329-5", "2011-3", null));

        assertThat(resposta.apelido()).isEqualTo("Amarok preta");
        verify(tabelaFipe, never()).consultar(anyString(), anyString());
        verify(carros, never()).registrar(any());
    }

    @Test
    void trocarOAnoConsultaAFipeDeNovo() {
        when(veiculos.findById(ID)).thenReturn(Optional.of(Veiculo.novo(AMAROK_DA_CASA, AMAROK, AGORA)));
        var ano2012 = new ConsultaFipe("005329-5", "2012-3", "VW - VolksWagen", "AMAROK CD2.0", 2012, "Diesel",
                new BigDecimal("62000.00"), "11/2026");
        when(tabelaFipe.consultar("005329-5", "2012-3")).thenReturn(ano2012);
        when(carros.historicoDos(List.of("005329-5"))).thenReturn(List.of(
                new ValorRegistrado("005329-5", "2011-3", "2011", "11/2026", new BigDecimal("59777.00")),
                new ValorRegistrado("005329-5", "2012-3", "2012", "11/2026", new BigDecimal("62000.00"))));

        var resposta = service.atualizar(ID, new VeiculoInput("Amarok", "005329-5", "2012-3", null));

        assertThat(resposta.ano()).isEqualTo(2012);
        verify(carros).registrar(ano2012.paraHistorico());
        assertThat(resposta.historico()).singleElement().satisfies(p -> assertThat(p.valor()).isEqualByComparingTo("62000.00"));
        assertThat(resposta.valorAtual()).isEqualByComparingTo("62000.00");
    }

    @Test
    void coletaSegueParaOProximoCarroQuandoUmFalha() {
        var amarok = Veiculo.novo(AMAROK_DA_CASA, AMAROK, AGORA);
        var uno = new ConsultaFipe("001234-5", "2020-1", "Fiat", "Uno", 2020, "Flex", new BigDecimal("40000.00"), "11/2026");
        var carroUno = Veiculo.novo(new VeiculoInput("Uno", "001234-5", "2020-1", null), uno, AGORA);
        when(veiculos.findAll()).thenReturn(List.of(amarok, carroUno));
        when(tabelaFipe.consultar("005329-5", "2011-3")).thenThrow(new ServicoIndisponivelException("fora do ar", null));
        when(tabelaFipe.consultar("001234-5", "2020-1")).thenReturn(uno);

        service.coletar();

        verify(carros).registrar(uno.paraHistorico());
    }

    @Test
    void historicoSoDoAnoModeloDoCarroMaisAsLinhasAntigasDoMesmoAno() {
        var amarok = com(Veiculo.novo(AMAROK_DA_CASA, AMAROK, AGORA), "id", ID);
        when(veiculos.findAllByOrderByApelidoAsc()).thenReturn(List.of(amarok));
        when(carros.historicoDos(List.of("005329-5"))).thenReturn(List.of(
                new ValorRegistrado("005329-5", null, "2011", "09/2026", new BigDecimal("60500.00")),
                new ValorRegistrado("005329-5", null, "2012", "09/2026", new BigDecimal("63000.00")),
                new ValorRegistrado("005329-5", "2011-3", "2011", "10/2026", new BigDecimal("60000.00")),
                new ValorRegistrado("005329-5", "2011-1", "2011", "10/2026", new BigDecimal("58000.00")),
                new ValorRegistrado("005329-5", "2011-3", "2011", "11/2026", new BigDecimal("59777.00"))));

        var lista = service.listar();

        assertThat(lista).singleElement().satisfies(v -> {
            assertThat(v.historico()).extracting(p -> p.valor().toPlainString())
                    .containsExactly("60500.00", "60000.00", "59777.00");
            assertThat(v.valorAtual()).isEqualByComparingTo("59777.00");
            assertThat(v.mesReferencia()).isEqualTo("11/2026");
        });
    }
}

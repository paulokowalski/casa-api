package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ComSol;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Dia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Envio;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Horas;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ResumoDia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.TipoAlerta;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ConsumoDaHora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ContagemHora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoRepository.ReferenciaHistorica;
import com.kowalski.casaapi.comum.RelogioConfig;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.config.monitor.MonitorProperties;
import com.kowalski.casaapi.geracao.GeracaoService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ArCondicionadoServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 14, 15, 0, 42);
    private static final LocalDate HOJE = AGORA.toLocalDate();
    private static final String QUARTO = "climate.ar_condicionado_quarto";

    private final ArCondicionadoRepository repository = mock(ArCondicionadoRepository.class);
    private final ProgramacaoDoArRepository programacoes = mock(ProgramacaoDoArRepository.class);
    private final GeracaoService geracao = mock(GeracaoService.class);
    private final Clock relogio = Clock.fixed(AGORA.atZone(RelogioConfig.FUSO_DA_CASA).toInstant(), RelogioConfig.FUSO_DA_CASA);

    private ArCondicionadoService service(boolean habilitado) {
        return new ArCondicionadoService(repository, programacoes, geracao,
                new MonitorProperties(habilitado, 90, null, null, null, null, null, null, null), relogio);
    }

    private final ArCondicionadoService service = service(true);

    private static Leitura leitura(String aparelho, String nome, String modo, Double ajustado, Double ambiente, Double filtro) {
        return new Leitura(aparelho, nome, modo, ajustado, ambiente, filtro, null);
    }

    @Nested
    class Registrar {

        @Test
        void gravaCadaAparelhoNoMinutoDaLeitura() {
            service.registrar(new Envio(List.of(
                    leitura(QUARTO, "Quarto", "cool", 23.0, 25.04, 62.0),
                    leitura("climate.ar_condicionado", "Sala", "off", 24.0, 27.0, null))));

            ArgumentCaptor<Leitura> l = ArgumentCaptor.forClass(Leitura.class);
            verify(repository, times(2)).gravar(org.mockito.ArgumentMatchers.eq(AGORA.withSecond(0)),
                    org.mockito.ArgumentMatchers.eq(AGORA), l.capture(), any());
            assertThat(l.getAllValues()).containsExactly(
                    leitura(QUARTO, "Quarto", "cool", 23.0, 25.0, 62.0),
                    leitura("climate.ar_condicionado", "Sala", "off", 24.0, 27.0, null));
        }

        @Test
        void valoresForaDaFaixaFicamSemValorENomeEmBrancoFicaNulo() {
            service.registrar(new Envio(List.of(leitura(QUARTO, "  ", "cool", Double.NaN, 99.0, 101.0),
                    leitura("climate.b", "x".repeat(150), "cool", -41.0, 20.0, -1.0))));

            ArgumentCaptor<Leitura> l = ArgumentCaptor.forClass(Leitura.class);
            verify(repository, times(2)).gravar(any(), any(), l.capture(), any());
            assertThat(l.getAllValues()).containsExactly(leitura(QUARTO, null, "cool", null, null, null),
                    leitura("climate.b", "x".repeat(100), "cool", null, 20.0, null));
        }

        @Test
        void potenciaForaDaFaixaFicaSemValor() {
            service.registrar(new Envio(List.of(new Leitura(QUARTO, "Q", "cool", 23.0, 25.0, null, 1169.4),
                    new Leitura("climate.b", "B", "off", 23.0, 25.0, null, -1.0),
                    new Leitura("climate.c", "C", "cool", 23.0, 25.0, null, 20001.0),
                    new Leitura("climate.d", "D", "cool", 23.0, 25.0, null, Double.NaN))));

            ArgumentCaptor<Leitura> l = ArgumentCaptor.forClass(Leitura.class);
            verify(repository, times(4)).gravar(any(), any(), l.capture(), any());
            assertThat(l.getAllValues()).extracting(Leitura::potencia).containsExactly(1169.4, null, null, null);
        }

        @Test
        void modoDesconhecidoERecusadoSemGravarNenhum() {
            assertThatThrownBy(() -> service.registrar(new Envio(List.of(leitura(QUARTO, "Q", "cool", 23.0, 25.0, null),
                    leitura("climate.b", "B", "turbo", 23.0, 25.0, null)))))
                    .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("modo");
            verify(repository, never()).gravar(any(), any(), any(), any());
        }

        @Test
        void bancoForaDoArViraServicoIndisponivel() {
            doThrow(new DataAccessResourceFailureException("fora")).when(repository).criarTabela();

            assertThatThrownBy(() -> service.registrar(new Envio(List.of(leitura(QUARTO, "Q", "cool", 23.0, 25.0, null)))))
                    .isInstanceOf(ServicoIndisponivelException.class);
        }
    }

    @Nested
    class Regua {

        private Leitura comPotencia(String modo, double ajustado, double ambiente, double potencia) {
            return new Leitura(QUARTO, "Quarto", modo, ajustado, ambiente, null, potencia);
        }

        private Esforco gravado() {
            ArgumentCaptor<Esforco> e = ArgumentCaptor.forClass(Esforco.class);
            verify(repository, org.mockito.Mockito.atLeastOnce()).gravar(any(), any(), any(), e.capture());
            return e.getValue();
        }

        @Test
        void comHistoricoOEsforcoGravadoVemDaPotencia() {
            when(repository.referencias(HOJE.minusDays(30).atStartOfDay()))
                    .thenReturn(List.of(new ReferenciaHistorica(QUARTO, 1600.0, 700)));

            service.registrar(new Envio(List.of(comPotencia("cool", 23.0, 27.0, 400.0))));

            assertThat(gravado()).isEqualTo(Esforco.BAIXO);
        }

        @Test
        void semHistoricoUsaAEtiqueta() {
            when(repository.potenciasNominais()).thenReturn(Map.of(QUARTO, 1000.0));

            service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));

            assertThat(gravado()).isEqualTo(Esforco.MAXIMO);
        }

        @Test
        void semHistoricoNemEtiquetaVaiPelaTemperatura() {
            service.registrar(new Envio(List.of(comPotencia("cool", 23.0, 25.0, 100.0))));

            assertThat(gravado()).isEqualTo(Esforco.MAXIMO);
        }

        @Test
        void aReguaECalculadaUmaVezPorDia() {
            service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));
            service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));

            verify(repository, times(1)).referencias(any());
            verify(repository, times(1)).potenciasNominais();
        }

        @Test
        void cadastrarAEtiquetaGravaERefazARegua() {
            service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));
            service.definirPotenciaNominal(QUARTO, 1000.0);
            service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));

            verify(repository).definirPotenciaNominal(QUARTO, 1000.0);
            verify(repository, times(2)).potenciasNominais();
        }

        @Test
        void etiquetaSalvaEnquantoAReguaEraCalculadaNaoSePerde() {
            boolean[] salvou = {false};
            when(repository.potenciasNominais()).thenAnswer(_ -> {
                if (!salvou[0]) {
                    salvou[0] = true;
                    service.definirPotenciaNominal(QUARTO, 1000.0);
                }
                return Map.of();
            });

            service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));
            service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));

            verify(repository, times(2)).potenciasNominais();
        }

        private ArCondicionadoService serviceNoRelogio(LocalDateTime[] agora) {
            Clock c = mock(Clock.class);
            when(c.getZone()).thenReturn(RelogioConfig.FUSO_DA_CASA);
            when(c.instant()).thenAnswer(_ -> agora[0].atZone(RelogioConfig.FUSO_DA_CASA).toInstant());
            return new ArCondicionadoService(repository, programacoes, geracao,
                    new MonitorProperties(true, 90, null, null, null, null, null, null, null), c);
        }

        @Test
        void aReguaERefeitaNaViradaDoDiaDoMesEDoAno() {
            LocalDateTime[] agora = {LocalDateTime.of(2026, 11, 30, 23, 59)};
            ArCondicionadoService s = serviceNoRelogio(agora);

            s.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));
            agora[0] = LocalDateTime.of(2026, 12, 1, 0, 0);
            s.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));
            agora[0] = LocalDateTime.of(2027, 1, 1, 0, 0);
            s.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0))));

            verify(repository).referencias(LocalDate.of(2026, 10, 31).atStartOfDay());
            verify(repository).referencias(LocalDate.of(2026, 11, 1).atStartOfDay());
            verify(repository).referencias(LocalDate.of(2026, 12, 2).atStartOfDay());
            verify(repository, times(3)).potenciasNominais();
        }

        @Test
        void bancoFalhandoAoLerAReguaDeixaRegistrarIndisponivel() {
            when(repository.potenciasNominais()).thenThrow(new DataAccessResourceFailureException("fora"));

            assertThatThrownBy(() -> service.registrar(new Envio(List.of(comPotencia("cool", 24.0, 24.0, 900.0)))))
                    .isInstanceOf(ServicoIndisponivelException.class);
            verify(repository, never()).gravar(any(), any(), any(), any());
        }

        @Test
        void bancoFalhandoAoLerAReferenciaDeixaAgoraIndisponivel() {
            LocalDateTime em = AGORA.withSecond(0);
            when(repository.minutos(any(), any())).thenReturn(List.of(
                    new Minuto(em, em, leitura(QUARTO, "Quarto", "cool", 24.0, 24.0, null))));
            when(repository.referencias(any())).thenThrow(new DataAccessResourceFailureException("fora"));

            assertThatThrownBy(service::agora).isInstanceOf(ServicoIndisponivelException.class);
        }

        @Test
        void agoraComArNoMaximoPelaPotenciaESemTemperaturaAlertaSemErro() {
            List<Minuto> m = new ArrayList<>();
            for (int i = 70; i >= 0; i--) {
                LocalDateTime em = AGORA.withSecond(0).minusMinutes(i);
                m.add(new Minuto(em, em, new Leitura(QUARTO, "Quarto", "cool", 24.0, null, null, 1500.0), Esforco.MAXIMO));
            }
            when(repository.minutos(any(), any())).thenReturn(m);

            Agora r = service.agora();

            assertThat(r.alertas()).extracting(ArCondicionadoDtos.Alerta::tipo).containsExactly(TipoAlerta.COMPRESSOR_NO_MAXIMO);
            assertThat(r.alertas().getFirst().detalhe()).startsWith("Ambiente sem leitura");
        }

        @Test
        void apagarAEtiquetaGravaSemValor() {
            service.definirPotenciaNominal(QUARTO, null);

            verify(repository).definirPotenciaNominal(QUARTO, null);
        }

        @Test
        void agoraMostraAEtiquetaEAReferenciaDeCadaAr() {
            when(repository.potenciasNominais()).thenReturn(Map.of(QUARTO, 1000.0));
            when(repository.referencias(any())).thenReturn(List.of(new ReferenciaHistorica(QUARTO, 1600.0, 700)));
            LocalDateTime em = AGORA.withSecond(0);
            when(repository.minutos(any(), any())).thenReturn(List.of(
                    new Minuto(em, em, leitura(QUARTO, "Quarto", "cool", 24.0, 24.0, null)),
                    new Minuto(em, em, leitura("climate.sala", "Sala", "off", 24.0, 24.0, null))));

            Agora r = service.agora();

            assertThat(r.aparelhos()).filteredOn(a -> a.aparelho().equals(QUARTO)).singleElement()
                    .satisfies(a -> assertThat(a.potenciaNominal()).isEqualTo(1000.0))
                    .satisfies(a -> assertThat(a.referencia()).isEqualTo(1600.0));
            assertThat(r.aparelhos()).filteredOn(a -> a.aparelho().equals("climate.sala")).singleElement()
                    .satisfies(a -> assertThat(a.potenciaNominal()).isNull())
                    .satisfies(a -> assertThat(a.referencia()).isNull());
        }
    }

    @Nested
    class AgoraTest {

        @Test
        void semLeiturasRespondeIndisponivel() {
            when(repository.minutos(any(), any())).thenReturn(List.of());

            assertThatThrownBy(service::agora).isInstanceOf(ServicoIndisponivelException.class)
                    .hasMessageContaining("Nenhuma leitura");
        }

        @Test
        void olhaDesdeOInicioDeOntemEMontaAparelhosEAlertas() {
            List<Minuto> m = new ArrayList<>();
            for (int i = 90; i >= 0; i--) {
                LocalDateTime em = AGORA.withSecond(0).minusMinutes(i);
                m.add(new Minuto(em, em.plusSeconds(5), leitura(QUARTO, "Quarto", "cool", 23.0, 25.0, 50.0)));
            }
            when(repository.minutos(HOJE.minusDays(1).atStartOfDay(), AGORA.withSecond(0).plusMinutes(1))).thenReturn(m);

            Agora r = service.agora();

            assertThat(r.aparelhos()).hasSize(1);
            assertThat(r.aparelhos().getFirst().minutosNoMaximo()).isEqualTo(91);
            assertThat(r.alertas()).extracting(ArCondicionadoDtos.Alerta::tipo)
                    .containsExactly(TipoAlerta.COMPRESSOR_NO_MAXIMO, TipoAlerta.AJUSTE_BAIXO);
        }

        @Test
        void cadaArTrazASuaProgramacaoEQuemNaoTemFicaSemValor() {
            LocalDateTime em = AGORA.withSecond(0);
            when(repository.minutos(any(), any())).thenReturn(List.of(
                    new Minuto(em, em, leitura(QUARTO, "Quarto", "cool", 24.0, 24.0, null)),
                    new Minuto(em, em, leitura("climate.sala", "Sala", "cool", 24.0, 24.0, null))));
            when(programacoes.todas()).thenReturn(List.of(new Programacao(QUARTO, em.plusHours(2), null, false, 16)));

            Agora r = service.agora();

            assertThat(r.aparelhos().getFirst().desligaEm()).isEqualTo(em.plusHours(2));
            assertThat(r.aparelhos().getFirst().limiteLigadoHoras()).isEqualTo(16);
            assertThat(r.aparelhos().getLast().desligaEm()).isNull();
            assertThat(r.aparelhos().getLast().limiteLigadoHoras()).isNull();
            verify(programacoes).criarTabela();
        }
    }

    @Nested
    class DiaTest {

        @Test
        void umResumoPorAparelhoEmOrdemDeNome() {
            LocalDateTime em = HOJE.atTime(10, 0);
            when(repository.minutos(HOJE.atStartOfDay(), HOJE.plusDays(1).atStartOfDay())).thenReturn(List.of(
                    new Minuto(em, em, leitura("climate.z", "Sala", "off", 24.0, 27.0, null)),
                    new Minuto(em, em, leitura(QUARTO, "Quarto", "cool", 23.0, 25.0, null))));

            Dia d = service.dia(HOJE);

            assertThat(d.data()).isEqualTo(HOJE);
            assertThat(d.aparelhos()).extracting(a -> a.resumo().nome()).containsExactly("Quarto", "Sala");
        }

        @Test
        void diaSemLeiturasNaoTemAparelhos() {
            when(repository.minutos(any(), any())).thenReturn(List.of());

            assertThat(service.dia(HOJE).aparelhos()).isEmpty();
        }
    }

    @Nested
    class Periodos {

        @Test
        void diasRepassaOIntervaloInteiro() {
            List<ResumoDia> resumo = List.of(new ResumoDia(HOJE, QUARTO, "Quarto", 60, 10, 120, 23.0, 25.0, null, 0));
            when(repository.porDia(HOJE.minusDays(6).atStartOfDay(), HOJE.plusDays(1).atStartOfDay())).thenReturn(resumo);

            assertThat(service.dias(HOJE.minusDays(6), HOJE)).isEqualTo(resumo);
        }

        @Test
        void intervaloInvertidoOuLongoDemaisERecusado() {
            assertThatThrownBy(() -> service.dias(HOJE, HOJE.minusDays(1))).isInstanceOf(RegraDeNegocioException.class);
            assertThatThrownBy(() -> service.dias(HOJE.minusDays(366), HOJE)).isInstanceOf(RegraDeNegocioException.class);
            assertThatThrownBy(() -> service.horas(HOJE, HOJE.minusDays(1))).isInstanceOf(RegraDeNegocioException.class);
            assertThatThrownBy(() -> service.horas(HOJE.minusDays(366), HOJE)).isInstanceOf(RegraDeNegocioException.class);
            assertThat(service.dias(HOJE.minusDays(365), HOJE)).isEmpty();
        }

        @Test
        void horasViramPercentualPorHoraESemLeituraFicaNulo() {
            when(repository.porHora(HOJE.minusDays(29).atStartOfDay(), HOJE.plusDays(1).atStartOfDay())).thenReturn(List.of(
                    new ContagemHora(QUARTO, "Quarto", 0, 60, 60),
                    new ContagemHora(QUARTO, "Quarto", 10, 120, 53),
                    new ContagemHora("climate.a", "Sala", 12, 60, 0)));

            List<Horas> r = service.horas(HOJE.minusDays(29), HOJE);

            assertThat(r).extracting(Horas::nome).containsExactly("Quarto", "Sala");
            List<Integer> quarto = r.getFirst().percentualLigado();
            assertThat(quarto).hasSize(24);
            assertThat(quarto.get(0)).isEqualTo(100);
            assertThat(quarto.get(10)).isEqualTo(44);
            assertThat(quarto.get(1)).isNull();
            assertThat(r.getLast().percentualLigado().get(12)).isZero();
        }

        @Test
        void horasSemNomeUsamOEntityId() {
            when(repository.porHora(any(), any())).thenReturn(List.of(new ContagemHora("climate.sem_nome", null, 3, 60, 30)));

            assertThat(service.horas(HOJE, HOJE)).singleElement().extracting(Horas::nome).isEqualTo("climate.sem_nome");
        }
    }

    @Nested
    class Sol {

        @Test
        void cruzaOConsumoComAGeracaoDoMesmoIntervalo() {
            LocalDate de = HOJE.minusDays(2);
            LocalDateTime meioDia = HOJE.atTime(12, 0);
            when(repository.kwhPorHora(de.atStartOfDay(), HOJE.plusDays(1).atStartOfDay()))
                    .thenReturn(List.of(new ConsumoDaHora(QUARTO, meioDia, 2.0)));
            when(geracao.potenciaPorHora(de, HOJE)).thenReturn(new TreeMap<>(Map.of(meioDia, 500.0)));

            assertThat(service.sol(de, HOJE)).containsExactly(new ComSol(QUARTO, 2.0, 0.5));
        }

        @Test
        void intervaloInvertidoOuLongoDemaisERecusado() {
            assertThatThrownBy(() -> service.sol(HOJE, HOJE.minusDays(1))).isInstanceOf(RegraDeNegocioException.class);
            assertThatThrownBy(() -> service.sol(HOJE.minusDays(366), HOJE)).isInstanceOf(RegraDeNegocioException.class);
            assertThat(service.sol(HOJE.minusDays(365), HOJE)).isEmpty();
        }

        @Test
        void bancoOuHistoricoForaDoArViramServicoIndisponivel() {
            when(repository.kwhPorHora(any(), any())).thenThrow(new DataAccessResourceFailureException("fora")).thenReturn(List.of());
            assertThatThrownBy(() -> service.sol(HOJE, HOJE)).isInstanceOf(ServicoIndisponivelException.class);

            when(geracao.potenciaPorHora(any(), any())).thenThrow(new ServicoIndisponivelException("fora", null));
            assertThatThrownBy(() -> service.sol(HOJE, HOJE)).isInstanceOf(ServicoIndisponivelException.class);
        }
    }

    @Nested
    class BancoForaDoAr {

        @Test
        void consultasViramServicoIndisponivel() {
            when(repository.minutos(any(), any())).thenThrow(new DataAccessResourceFailureException("fora"));
            when(repository.porDia(any(), any())).thenThrow(new DataAccessResourceFailureException("fora"));
            when(repository.porHora(any(), any())).thenThrow(new DataAccessResourceFailureException("fora"));

            assertThatThrownBy(service::agora).isInstanceOf(ServicoIndisponivelException.class);
            assertThatThrownBy(() -> service.dia(HOJE)).isInstanceOf(ServicoIndisponivelException.class);
            assertThatThrownBy(() -> service.dias(HOJE, HOJE)).isInstanceOf(ServicoIndisponivelException.class);
            assertThatThrownBy(() -> service.horas(HOJE, HOJE)).isInstanceOf(ServicoIndisponivelException.class);
        }
    }

    @Nested
    class Limpeza {

        @Test
        void apagaOQuePassouDaRetencao() {
            service.limparAntigas();

            verify(repository).apagarAntesDe(HOJE.minusDays(90).atStartOfDay());
        }

        @Test
        void monitoramentoDesligadoNaoApaga() {
            service(false).limparAntigas();

            verify(repository, never()).apagarAntesDe(any());
        }

        @Test
        void falhaDoBancoNaLimpezaNaoDerrubaOAgendamento() {
            when(repository.apagarAntesDe(any())).thenThrow(new DataAccessResourceFailureException("fora"));

            service.limparAntigas();

            verify(repository).apagarAntesDe(any());
        }
    }
}

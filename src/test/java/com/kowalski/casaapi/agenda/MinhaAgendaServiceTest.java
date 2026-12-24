package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.agenda.AgendaDtos.CompromissoInput;
import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MinhaAgendaServiceTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    static final ZoneId FUSO_DA_CASA = ZoneId.of("America/Sao_Paulo");
    static final LocalDateTime DEZ_DA_NOITE = HOJE.atTime(22, 0);
    final CompromissoRepository compromissos = mock(CompromissoRepository.class);
    final FontesDaAgenda fontes = mock(FontesDaAgenda.class);
    final PessoaService pessoas = mock(PessoaService.class);
    final Telegram telegram = mock(Telegram.class);
    final MinhaAgendaService service = servicoComRelogio(
            Clock.fixed(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    final MinhaAgendaService serviceAsDezDaNoite = servicoComRelogio(
            Clock.fixed(DEZ_DA_NOITE.atZone(FUSO_DA_CASA).toInstant(), FUSO_DA_CASA));
    final Pessoa eu = new Pessoa();

    private MinhaAgendaService servicoComRelogio(Clock relogio) {
        return new MinhaAgendaService(compromissos, fontes, pessoas, new UsuarioLogado(), telegram, relogio);
    }

    @BeforeEach
    void logar() {
        Login.como(7L, "Paulo", Papel.USUARIO);
        com(eu, "id", 7L);
        when(pessoas.referencia(7L)).thenReturn(eu);
        when(compromissos.save(any())).thenAnswer(i -> {
            Compromisso c = i.getArgument(0);
            ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
            return c;
        });
    }

    @AfterEach
    void sair() {
        SecurityContextHolder.clearContext();
    }

    static CompromissoInput input(String titulo, LocalDate data, LocalTime hora, Alerta alerta) {
        return new CompromissoInput(titulo, data, hora, " Clínica ", null, alerta);
    }

    Compromisso existente(Long dono) {
        Compromisso c = Compromisso.novo(dono, java.time.Instant.parse("2026-12-01T12:00:00Z"));
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        c.definir("Dentista", HOJE, null, null, null, null, Alerta.NO_DIA);
        return c;
    }

    @Test
    void criaParaOUsuarioLogado() {
        ItemAgenda r = service.criar(input(" Dentista ", HOJE.plusDays(3), LocalTime.of(14, 30), Alerta.UMA_HORA_ANTES));

        assertThat(r.titulo()).isEqualTo("Dentista");
        assertThat(r.local()).isEqualTo("Clínica");
        assertThat(r.tipo()).isEqualTo(TipoItem.COMPROMISSO);
        verify(compromissos).save(argThat(c -> c.getPessoaId().equals(7L)
                && c.getCriadoEm().equals(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC))
                && c.getAtualizadoEm().equals(c.getCriadoEm())));
    }

    @Test
    void alertaPadraoENoDia() {
        assertThat(service.criar(input("Dentista", HOJE, null, null)).alerta()).isEqualTo(Alerta.NO_DIA);
    }

    @Test
    void alertaNaHoraExigeHora() {
        assertThatThrownBy(() -> service.criar(input("Dentista", HOJE, null, Alerta.NA_HORA)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("hora");
    }

    @Test
    void localEObservacaoEmBrancoSaoGravadosComoNulos() {
        ItemAgenda r = service.criar(new CompromissoInput("Dentista", HOJE, null, "   ", "", null));

        assertThat(r.local()).isNull();
        assertThat(r.detalhe()).isNull();
    }

    @Test
    void naoMexeNoCompromissoDeOutraPessoa() {
        Compromisso alheio = existente(99L);
        when(compromissos.findById(alheio.getId())).thenReturn(Optional.of(alheio));

        assertThatThrownBy(() -> service.marcarConcluido(alheio.getId(), true)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.excluir(alheio.getId())).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(alheio.isConcluido()).isFalse();
    }

    @Test
    void juntaCompromissosEAutomaticosEmOrdem() {
        Compromisso c = existente(7L);
        c.definir("Dentista", HOJE.plusDays(2), null, LocalTime.of(9, 0), null, null, Alerta.NO_DIA);
        ItemAgenda conta = new ItemAgenda("conta:1", TipoItem.CONTA, HOJE.plusDays(1), null, "Energia", null, null,
                BigDecimal.TEN, false, null, null, "/gestao-financeira");
        when(compromissos.queTocamOPeriodo(7L, HOJE, HOJE.plusDays(30))).thenReturn(List.of(c));
        when(fontes.automaticos(eu, HOJE, HOJE.plusDays(30))).thenReturn(List.of(conta));

        assertThat(service.itens(HOJE, HOJE.plusDays(30))).extracting(ItemAgenda::titulo).containsExactly("Energia", "Dentista");
    }

    @Test
    void periodoLimitado() {
        assertThatThrownBy(() -> service.itens(HOJE, HOJE.plusDays(500))).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.itens(HOJE, HOJE.minusDays(1))).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void testeDoTelegramExigeChat() {
        when(telegram.disponivel()).thenReturn(true);

        assertThatThrownBy(service::testarTelegram).isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("chat");
    }

    static CompromissoInput ferias(LocalDate de, LocalDate ate, LocalTime hora, Alerta alerta) {
        return new CompromissoInput("Férias", de, hora, null, null, alerta, ate);
    }

    @Test
    void periodoDeVariosDiasGuardaOUltimoDiaESemHora() {
        ItemAgenda r = service.criar(ferias(HOJE.plusDays(10), HOJE.plusDays(24), LocalTime.of(9, 0), Alerta.NA_VESPERA));

        assertThat(r.data()).isEqualTo(HOJE.plusDays(10));
        assertThat(r.dataFim()).isEqualTo(HOJE.plusDays(24));
        assertThat(r.hora()).isNull();
        assertThat(r.alerta()).isEqualTo(Alerta.NA_VESPERA);
    }

    @Test
    void ultimoDiaIgualAoPrimeiroEUmDiaSo() {
        assertThat(service.criar(ferias(HOJE, HOJE, null, Alerta.NO_DIA)).dataFim()).isNull();
    }

    @Test
    void periodoNaoTerminaAntesDeComecarNemPassaDeUmAno() {
        assertThatThrownBy(() -> service.criar(ferias(HOJE, HOJE.minusDays(1), null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("antes do primeiro");
        assertThatThrownBy(() -> service.criar(ferias(HOJE, HOJE.plusDays(400), null, null)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("até 366 dias");
    }

    @Test
    void periodoNaoAceitaAlertaComHora() {
        assertThatThrownBy(() -> service.criar(ferias(HOJE, HOJE.plusDays(5), null, Alerta.UMA_HORA_ANTES)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("período não tem hora");
    }

    @Test
    void periodoQueComecouAntesApareceNaConsulta() {
        Compromisso c = existente(7L);
        c.definir("Férias", HOJE.minusDays(3), HOJE.plusDays(4), null, null, null, Alerta.NO_DIA);
        when(compromissos.queTocamOPeriodo(7L, HOJE, HOJE.plusDays(30))).thenReturn(List.of(c));
        when(fontes.automaticos(eu, HOJE, HOJE.plusDays(30))).thenReturn(List.of());

        assertThat(service.itens(HOJE, HOJE.plusDays(30))).singleElement().satisfies(i -> {
            assertThat(i.data()).isEqualTo(HOJE.minusDays(3));
            assertThat(i.dataFim()).isEqualTo(HOJE.plusDays(4));
        });
    }

    static CompromissoInput repetindo(LocalDate data, Repeticao repeticao, LocalDate ate) {
        return new CompromissoInput("Aula", data, LocalTime.of(19, 0), null, null, Alerta.UMA_HORA_ANTES, null, repeticao, ate);
    }

    @Test
    void compromissoQueSeRepeteApareceEmCadaDataDoPeriodo() {
        Compromisso c = existente(7L);
        c.definir("Aula", HOJE.minusDays(14), null, LocalTime.of(19, 0), null, null, Alerta.NO_DIA, Repeticao.SEMANAL, null);
        when(compromissos.queTocamOPeriodo(7L, HOJE, HOJE.plusDays(13))).thenReturn(List.of(c));
        when(fontes.automaticos(eu, HOJE, HOJE.plusDays(13))).thenReturn(List.of());

        List<ItemAgenda> itens = service.itens(HOJE, HOJE.plusDays(13));

        assertThat(itens).extracting(ItemAgenda::data).containsExactly(HOJE, HOJE.plusDays(7));
        assertThat(itens).extracting(ItemAgenda::chave).doesNotHaveDuplicates()
                .allMatch(k -> k.startsWith("compromisso:" + c.getId() + ":"));
        assertThat(itens.getFirst().repeteDesde()).isEqualTo(HOJE.minusDays(14));
        assertThat(itens.getFirst().repeticao()).isEqualTo(Repeticao.SEMANAL);
    }

    @Test
    void guardaARepeticaoEOFim() {
        ItemAgenda r = service.criar(repetindo(HOJE, Repeticao.MENSAL, HOJE.plusMonths(6)));

        assertThat(r.repeticao()).isEqualTo(Repeticao.MENSAL);
        assertThat(r.repetirAte()).isEqualTo(HOJE.plusMonths(6));
        assertThat(r.chave()).endsWith(":" + HOJE);
    }

    @Test
    void repeticaoNaoValeParaPeriodoNemTerminaAntesDeComecar() {
        CompromissoInput periodo = new CompromissoInput("Férias", HOJE, null, null, null, Alerta.NO_DIA, HOJE.plusDays(5),
                Repeticao.ANUAL, null);
        assertThatThrownBy(() -> service.criar(periodo)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("período");
        assertThatThrownBy(() -> service.criar(repetindo(HOJE, Repeticao.SEMANAL, HOJE.minusDays(1))))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("termina antes");
    }

    @Test
    void compromissoQueSeRepeteNaoEMarcadoComoFeito() {
        Compromisso c = existente(7L);
        c.definir("Aula", HOJE, null, null, null, null, Alerta.NO_DIA, Repeticao.SEMANAL, null);
        when(compromissos.findById(c.getId())).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.marcarConcluido(c.getId(), true)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(c.isConcluido()).isFalse();
    }

    private Compromisso feito(LocalDate data) {
        return feito(data, null, null);
    }

    private Compromisso feito(LocalDate data, LocalDate dataFim, LocalTime hora) {
        Compromisso c = existente(7L);
        c.definir("Dentista", data, dataFim, hora, null, null, Alerta.NO_DIA);
        c.marcarConcluido(true);
        when(compromissos.findById(c.getId())).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void feitoQuePassaASeRepetirVoltaAAbrir() {
        Compromisso c = feito(HOJE);

        assertThat(service.atualizar(c.getId(), repetindo(HOJE, Repeticao.SEMANAL, null)).concluido()).isFalse();
        service.atualizar(c.getId(), input("Dentista", HOJE, null, Alerta.NO_DIA));
        assertThat(c.isConcluido()).isFalse();
    }

    @Test
    void repeticaoGravadaComoFeitaNaoVemComoFeita() {
        Compromisso c = existente(7L);
        c.definir("Aula", HOJE, null, null, null, null, Alerta.NO_DIA, Repeticao.SEMANAL, null);
        ReflectionTestUtils.setField(c, "concluido", true);
        when(compromissos.queTocamOPeriodo(7L, HOJE, HOJE.plusDays(7))).thenReturn(List.of(c));

        assertThat(service.itens(HOJE, HOJE.plusDays(7))).hasSize(2).noneMatch(ItemAgenda::concluido);
    }

    @Test
    void feitoRemarcadoParaHojeOuDepoisReabre() {
        Compromisso paraDepois = feito(HOJE.minusDays(1));
        Compromisso paraHoje = feito(HOJE.minusDays(1));

        assertThat(service.atualizar(paraDepois.getId(), input("Dentista", HOJE.plusDays(1), null, Alerta.NO_DIA)).concluido()).isFalse();
        assertThat(service.atualizar(paraHoje.getId(), input("Dentista", HOJE, null, Alerta.NO_DIA)).concluido()).isFalse();
    }

    @Test
    void feitoComADataCorrigidaParaTrasOuSemMudarADataContinuaFeito() {
        Compromisso paraTras = feito(HOJE);
        Compromisso soOTitulo = feito(HOJE.plusDays(1));

        assertThat(service.atualizar(paraTras.getId(), input("Dentista", HOJE.minusDays(1), null, Alerta.NO_DIA)).concluido()).isTrue();
        assertThat(service.atualizar(soOTitulo.getId(), input("Médico", HOJE.plusDays(1), null, Alerta.NO_DIA)).concluido()).isTrue();
    }

    @Test
    void oItemLevaQuandoFoiMarcadoNoFusoDaCasa() {
        ItemAgenda novo = serviceAsDezDaNoite.criar(input("Dentista", HOJE.plusDays(3), null, Alerta.NO_DIA));

        assertThat(novo.marcadoEm()).isEqualTo(DEZ_DA_NOITE);
    }

    @Test
    void quandoFoiMarcadoNaoSaiNaResposta() {
        ItemAgenda novo = service.criar(input("Dentista", HOJE.plusDays(3), null, Alerta.NO_DIA));

        assertThat(new JsonMapper().writeValueAsString(novo)).contains("Dentista").doesNotContain("marcadoEm");
    }

    @Test
    void periodoFeitoQueComecouAntesMasTerminaHojeReabreAoMudarAData() {
        Compromisso c = feito(HOJE.minusDays(5));

        assertThat(service.atualizar(c.getId(), new CompromissoInput("Viagem", HOJE.minusDays(2), null, null, null,
                Alerta.NO_DIA, HOJE)).concluido()).isFalse();
    }

    private boolean continuaFeitoAsDezDaNoite(Compromisso c, LocalDate data, LocalTime hora) {
        return serviceAsDezDaNoite.atualizar(c.getId(), input("Dentista", data, hora, Alerta.NO_DIA)).concluido();
    }

    @Test
    void feitoComAHoraAdiadaNoMesmoDiaReabre() {
        assertThat(continuaFeitoAsDezDaNoite(feito(HOJE, null, LocalTime.of(10, 0)), HOJE, LocalTime.of(23, 0))).isFalse();
        assertThat(continuaFeitoAsDezDaNoite(feito(HOJE, null, LocalTime.of(10, 0)), HOJE, LocalTime.of(22, 0))).isFalse();
    }

    @Test
    void feitoRemarcadoParaUmHorarioQueJaPassouContinuaFeito() {
        assertThat(continuaFeitoAsDezDaNoite(feito(HOJE, null, LocalTime.of(10, 0)), HOJE, LocalTime.of(21, 59))).isTrue();
        assertThat(continuaFeitoAsDezDaNoite(feito(HOJE.minusDays(1), null, LocalTime.of(10, 0)), HOJE, LocalTime.of(11, 0))).isTrue();
    }

    @Test
    void feitoComHoraFuturaSemMudarNadaDeQuandoContinuaFeito() {
        assertThat(continuaFeitoAsDezDaNoite(feito(HOJE, null, LocalTime.of(23, 0)), HOJE, LocalTime.of(23, 0))).isTrue();
    }

    @Test
    void periodoFeitoComOFimEstendidoReabre() {
        Compromisso c = feito(HOJE.minusDays(5), HOJE.minusDays(1), null);

        assertThat(service.atualizar(c.getId(), ferias(HOJE.minusDays(5), HOJE.plusDays(2), null, Alerta.NO_DIA)).concluido()).isFalse();
    }

    @Test
    void periodoFeitoComOFimAindaNoPassadoOuIgualContinuaFeito() {
        Compromisso noPassado = feito(HOJE.minusDays(5), HOJE.minusDays(3), null);
        Compromisso igual = feito(HOJE.minusDays(5), HOJE.plusDays(2), null);

        assertThat(service.atualizar(noPassado.getId(), ferias(HOJE.minusDays(5), HOJE.minusDays(1), null, Alerta.NO_DIA)).concluido()).isTrue();
        assertThat(service.atualizar(igual.getId(), ferias(HOJE.minusDays(5), HOJE.plusDays(2), null, Alerta.NO_DIA)).concluido()).isTrue();
    }

    private Compromisso aulaSemanal(LocalDate ate) {
        Compromisso c = existente(7L);
        c.definir("Aula", HOJE, null, LocalTime.of(19, 0), null, null, Alerta.UMA_HORA_ANTES, Repeticao.SEMANAL, ate);
        when(compromissos.findById(c.getId())).thenReturn(Optional.of(c));
        when(compromissos.queTocamOPeriodo(eq(7L), any(), any())).thenReturn(List.of(c));
        return c;
    }

    private List<LocalDate> datasEmQuatroSemanas() {
        return service.itens(HOJE, HOJE.plusDays(27)).stream().map(ItemAgenda::data).toList();
    }

    @Test
    void pularUmaDataTiraSoEla() {
        Compromisso c = aulaSemanal(null);

        service.pularData(c.getId(), HOJE.plusDays(7));
        service.pularData(c.getId(), HOJE.plusDays(7));

        assertThat(datasEmQuatroSemanas()).containsExactly(HOJE, HOJE.plusDays(14), HOJE.plusDays(21));
        verify(compromissos, never()).delete(any());
    }

    @Test
    void pularNaoMudaQuandoFoiMarcadoPorqueOsAvisosDependemDisso() {
        Compromisso c = aulaSemanal(null);
        var antes = c.getAtualizadoEm();

        service.pularData(c.getId(), HOJE.plusDays(7));

        assertThat(c.getAtualizadoEm()).isEqualTo(antes);
    }

    @Test
    void soPulaDataDaRepeticao() {
        Compromisso aula = aulaSemanal(HOJE.plusDays(14));
        for (LocalDate fora : List.of(HOJE.minusDays(7), HOJE.plusDays(1), HOJE.plusDays(21)))
            assertThatThrownBy(() -> service.pularData(aula.getId(), fora)).isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Essa data não é da repetição");

        Compromisso dentista = existente(7L);
        when(compromissos.findById(dentista.getId())).thenReturn(Optional.of(dentista));
        assertThatThrownBy(() -> service.pularData(dentista.getId(), HOJE)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Essa data não é da repetição");
    }

    @Test
    void naoPulaDataDoCompromissoDeOutraPessoa() {
        Compromisso alheio = existente(99L);
        alheio.definir("Aula", HOJE, null, null, null, null, Alerta.NO_DIA, Repeticao.SEMANAL, null);
        when(compromissos.findById(alheio.getId())).thenReturn(Optional.of(alheio));

        assertThatThrownBy(() -> service.pularData(alheio.getId(), HOJE)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(alheio.ocorrenciasEntre(HOJE, HOJE)).containsExactly(HOJE);
    }

    @Test
    void pularAUltimaDataQueRestaExcluiOCompromisso() {
        Compromisso c = aulaSemanal(HOJE.plusDays(7));

        service.pularData(c.getId(), HOJE);
        verify(compromissos, never()).delete(any());
        service.pularData(c.getId(), HOJE.plusDays(7));
        verify(compromissos).delete(c);
    }

    @Test
    void pularNaRepeticaoSemFimNuncaExclui() {
        Compromisso c = existente(7L);
        c.definir("Aniversário", HOJE, null, null, null, null, Alerta.NO_DIA, Repeticao.ANUAL, null);
        when(compromissos.findById(c.getId())).thenReturn(Optional.of(c));

        service.pularData(c.getId(), HOJE);
        service.pularData(c.getId(), HOJE.plusYears(1));

        verify(compromissos, never()).delete(any());
        assertThat(c.ocorrenciasEntre(HOJE, HOJE.plusYears(3))).containsExactly(HOJE.plusYears(2), HOJE.plusYears(3));
    }

    @Test
    void editarSemMudarADataNemARepeticaoMantemAsPuladas() {
        Compromisso c = aulaSemanal(null);
        service.pularData(c.getId(), HOJE);

        service.atualizar(c.getId(), new CompromissoInput("Aula nova", HOJE, LocalTime.of(20, 0), "Sala 2", null, Alerta.NO_DIA,
                null, Repeticao.SEMANAL, HOJE.plusDays(60)));

        assertThat(datasEmQuatroSemanas()).containsExactly(HOJE.plusDays(7), HOJE.plusDays(14), HOJE.plusDays(21));
    }

    @Test
    void mudarAPrimeiraDataTrazDeVoltaAsPuladas() {
        Compromisso c = aulaSemanal(null);
        service.pularData(c.getId(), HOJE.plusDays(14));

        service.atualizar(c.getId(), repetindo(HOJE.plusDays(7), Repeticao.SEMANAL, null));

        assertThat(datasEmQuatroSemanas()).containsExactly(HOJE.plusDays(7), HOJE.plusDays(14), HOJE.plusDays(21));
    }

    @Test
    void mudarARepeticaoTrazDeVoltaAsPuladas() {
        Compromisso c = aulaSemanal(null);
        service.pularData(c.getId(), HOJE);

        service.atualizar(c.getId(), repetindo(HOJE, Repeticao.MENSAL, null));

        assertThat(datasEmQuatroSemanas()).containsExactly(HOJE);
    }

    @Test
    void naoDeixaARepeticaoSemNenhumaData() {
        Compromisso c = aulaSemanal(null);
        service.pularData(c.getId(), HOJE);

        assertThatThrownBy(() -> service.atualizar(c.getId(), repetindo(HOJE, Repeticao.SEMANAL, HOJE.plusDays(6))))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Todas as datas até esse fim foram puladas: escolha um fim mais longe ou exclua o compromisso");
    }
}

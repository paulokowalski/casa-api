package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.conta.ContaService;
import com.kowalski.casaapi.conta.LancamentoResponse;
import com.kowalski.casaapi.conta.TipoConta;
import com.kowalski.casaapi.crescimento.agenda.AgendaService;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.Compromisso;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.CompromissoDaCrianca;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.TipoCompromisso;
import com.kowalski.casaapi.fatura.FaturaResponse;
import com.kowalski.casaapi.fatura.FaturaService;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoDoCarro;
import com.kowalski.casaapi.veiculo.CuidadoService;
import com.kowalski.casaapi.veiculo.SituacaoDoCuidado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class FontesDaAgendaTest {

    final ContaService contas = mock(ContaService.class);
    final FaturaService faturas = mock(FaturaService.class);
    final AgendaService crescimento = mock(AgendaService.class);
    final EventoGoogleRepository google = mock(EventoGoogleRepository.class);
    final CuidadoService cuidados = mock(CuidadoService.class);
    final FontesDaAgenda fontes = new FontesDaAgenda(contas, faturas, crescimento, google, cuidados);
    final Pessoa pessoa = new Pessoa();

    static final LocalDate DE = LocalDate.of(2026, 12, 1);
    static final LocalDate ATE = LocalDate.of(2026, 12, 31);

    @BeforeEach
    void preparar() {
        com(pessoa, "id", 7L);
    }

    static LancamentoResponse lancamento(String descricao, LocalDate vencimento, boolean paga) {
        return new LancamentoResponse(UUID.randomUUID(), UUID.randomUUID(), descricao, "Casa", TipoConta.RECORRENTE,
                vencimento.toString().substring(0, 7), vencimento, null, null, new BigDecimal("99.90"), false, paga, null,
                false, false, false);
    }

    @Test
    void contasDoPeriodoPeloVencimento() {
        when(contas.lancamentos(7L, DE, ATE.withDayOfMonth(1))).thenReturn(List.of(
                lancamento("Energia", LocalDate.of(2026, 12, 10), false),
                lancamento("Água", LocalDate.of(2026, 12, 20), true)));

        List<ItemAgenda> r = fontes.automaticos(pessoa, LocalDate.of(2026, 12, 5), ATE);

        assertThat(r).extracting(ItemAgenda::titulo, ItemAgenda::concluido)
                .containsExactly(tuple("Energia", false), tuple("Água", true));
        assertThat(r).allMatch(i -> i.tipo() == TipoItem.CONTA && i.valor() != null);
    }

    static FaturaResponse fatura(UUID cartao, String nome, String mes, LocalDate vencimento, String total, boolean paga) {
        return new FaturaResponse(cartao, nome, mes, vencimento, new BigDecimal(total), paga, paga ? vencimento : null);
    }

    void faturasDaPessoa(LocalDate de, LocalDate ate, FaturaResponse... lista) {
        when(faturas.doPeriodo(7L, de, ate)).thenReturn(List.of(lista));
    }

    @Test
    void umaFaturaPorCartaoNoDiaDeVencimentoDentroDoPeriodo() {
        UUID azul = UUID.randomUUID();
        LocalDate fevereiro = LocalDate.of(2027, 2, 1);
        faturasDaPessoa(fevereiro, fevereiro,
                fatura(UUID.randomUUID(), "VERDE", "2027-02", LocalDate.of(2027, 2, 5), "80.00", false),
                fatura(azul, "AZUL", "2027-02", LocalDate.of(2027, 2, 28), "1500.00", false));

        List<ItemAgenda> r = fontes.faturas(7L, LocalDate.of(2027, 2, 6), LocalDate.of(2027, 2, 28));

        assertThat(r).singleElement().satisfies(f -> {
            assertThat(f.titulo()).isEqualTo("Fatura AZUL");
            assertThat(f.data()).isEqualTo(LocalDate.of(2027, 2, 28));
            assertThat(f.valor()).isEqualByComparingTo("1500.00");
            assertThat(f.chave()).isEqualTo("fatura:" + azul + ":2027-02");
            assertThat(f.concluido()).isFalse();
        });
    }

    @Test
    void faturaPagaDeUmCartaoNaoConcluiADoOutro() {
        LocalDate dia10 = LocalDate.of(2026, 12, 10);
        faturasDaPessoa(DE, DE, fatura(UUID.randomUUID(), "AZUL", "2026-12", dia10, "50.00", true),
                fatura(UUID.randomUUID(), "VERDE", "2026-12", dia10, "70.00", false));

        assertThat(fontes.faturas(7L, DE, ATE)).extracting(ItemAgenda::titulo, ItemAgenda::concluido)
                .containsExactly(tuple("Fatura AZUL", true), tuple("Fatura VERDE", false));
    }

    @Test
    void faturasDeVariosMesesSaoLidasNumaConsultaSo() {
        UUID azul = UUID.randomUUID();
        LocalDate janeiro = LocalDate.of(2027, 1, 1);
        faturasDaPessoa(DE, janeiro, fatura(azul, "AZUL", "2026-12", LocalDate.of(2026, 12, 10), "50.00", true),
                fatura(azul, "AZUL", "2027-01", LocalDate.of(2027, 1, 10), "70.00", false));

        assertThat(fontes.faturas(7L, DE, LocalDate.of(2027, 1, 31))).extracting(ItemAgenda::data, ItemAgenda::concluido)
                .containsExactly(tuple(LocalDate.of(2026, 12, 10), true), tuple(LocalDate.of(2027, 1, 10), false));
        verify(faturas, times(1)).doPeriodo(anyLong(), any(), any());
    }

    @Test
    void cartaoSemVencimentoFicaForaDaAgenda() {
        faturasDaPessoa(DE, DE, fatura(UUID.randomUUID(), "AZUL", "2026-12", null, "50.00", false));

        assertThat(fontes.faturas(7L, DE, ATE)).isEmpty();
    }

    @Test
    void faturaZeradaOuNegativaFicaForaDaAgenda() {
        LocalDate dia10 = LocalDate.of(2026, 12, 10);
        faturasDaPessoa(DE, DE, fatura(UUID.randomUUID(), "AZUL", "2026-12", dia10, "0.00", false),
                fatura(UUID.randomUUID(), "VERDE", "2026-12", dia10, "-15.00", false));

        assertThat(fontes.faturas(7L, DE, ATE)).isEmpty();
    }

    static CuidadoDoCarro cuidado(UUID id, String titulo, LocalDate data, Integer km) {
        return new CuidadoDoCarro(id, "Carro da família", titulo, data, km, SituacaoDoCuidado.EM_DIA);
    }

    @Test
    void cuidadosDoCarroDentroDoPeriodoAparecemParaQuemAdministra() {
        com(pessoa, "papel", Papel.ADMIN);
        UUID ipva = UUID.randomUUID();
        when(cuidados.emAberto()).thenReturn(List.of(cuidado(ipva, "IPVA", DE, null),
                cuidado(UUID.randomUUID(), "Seguro", ATE, null),
                cuidado(UUID.randomUUID(), "Licenciamento", DE.minusDays(1), null),
                cuidado(UUID.randomUUID(), "Pneus", ATE.plusDays(1), null),
                cuidado(UUID.randomUUID(), "Revisão", null, 50_000)));

        List<ItemAgenda> r = fontes.automaticos(pessoa, DE, ATE);

        assertThat(r).extracting(ItemAgenda::titulo)
                .containsExactly("IPVA · Carro da família", "Seguro · Carro da família");
        assertThat(r.getFirst()).satisfies(i -> {
            assertThat(i.chave()).isEqualTo("cuidado:" + ipva);
            assertThat(i.tipo()).isEqualTo(TipoItem.CUIDADO);
            assertThat(i.data()).isEqualTo(DE);
            assertThat(i.link()).isEqualTo("/carros");
            assertThat(i.concluido()).isFalse();
        });
    }

    @Test
    void cuidadosDoCarroNaoAparecemParaOsOutros() {
        when(cuidados.emAberto()).thenReturn(List.of(cuidado(UUID.randomUUID(), "IPVA", DE, null)));

        assertThat(fontes.automaticos(pessoa, DE, ATE)).isEmpty();
    }

    @Test
    void compromissosDasCriancasComOPrimeiroNomeELink() {
        UUID crianca = UUID.randomUUID();
        when(crescimento.doUsuario(7L, DE, ATE)).thenReturn(List.of(new CompromissoDaCrianca(crianca, "João Silva",
                new Compromisso(TipoCompromisso.MESVERSARIO, LocalDate.of(2026, 12, 10), 8, false, "Mêsversário · 7 meses",
                        "Hora da foto do álbum", List.of("mes-7")))));

        assertThat(fontes.crescimento(7L, DE, ATE)).singleElement().satisfies(i -> {
            assertThat(i.tipo()).isEqualTo(TipoItem.MESVERSARIO);
            assertThat(i.titulo()).isEqualTo("Mêsversário · 7 meses · João");
            assertThat(i.link()).isEqualTo("/crescimento?c=" + crianca + "&aba=album");
        });
    }

    @Test
    void consultaMarcadaLevaHoraSituacaoELinkDaAbaDeConsultas() {
        UUID crianca = UUID.randomUUID();
        when(crescimento.doUsuario(7L, DE, ATE)).thenReturn(List.of(new CompromissoDaCrianca(crianca, "Fulana Teste",
                new Compromisso(TipoCompromisso.CONSULTA, DE, 0, false, "Consulta", "Dra. Teste", List.of("c1"),
                        LocalTime.of(14, 30), true))));

        assertThat(fontes.crescimento(7L, DE, ATE)).singleElement().satisfies(i -> {
            assertThat(i.chave()).isEqualTo("consulta:c1");
            assertThat(i.titulo()).isEqualTo("Consulta · Fulana");
            assertThat(i.detalhe()).isEqualTo("Dra. Teste");
            assertThat(i.hora()).isEqualTo(LocalTime.of(14, 30));
            assertThat(i.concluido()).isTrue();
            assertThat(i.link()).isEqualTo("/crescimento?c=" + crianca + "&aba=consultas");
        });
    }
}

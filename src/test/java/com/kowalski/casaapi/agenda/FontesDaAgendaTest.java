package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.compra.CompraService;
import com.kowalski.casaapi.compra.TotalDoCartao;
import com.kowalski.casaapi.conta.ContaService;
import com.kowalski.casaapi.conta.LancamentoResponse;
import com.kowalski.casaapi.conta.TipoConta;
import com.kowalski.casaapi.crescimento.agenda.AgendaService;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.Compromisso;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.CompromissoDaCrianca;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.TipoCompromisso;
import com.kowalski.casaapi.fatura.FaturaService;
import com.kowalski.casaapi.pessoa.Pessoa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class FontesDaAgendaTest {

    final ContaService contas = mock(ContaService.class);
    final CompraService compras = mock(CompraService.class);
    final FaturaService faturas = mock(FaturaService.class);
    final AgendaService crescimento = mock(AgendaService.class);
    final EventoGoogleRepository google = mock(EventoGoogleRepository.class);
    final FontesDaAgenda fontes = new FontesDaAgenda(contas, compras, faturas, crescimento, google);
    final Pessoa pessoa = new Pessoa();

    static final LocalDate DE = LocalDate.of(2026, 12, 1);
    static final LocalDate ATE = LocalDate.of(2026, 12, 31);

    @BeforeEach
    void preparar() {
        com(pessoa, "id", 7L);
        when(compras.totaisDosCartoesComVencimento(anyLong(), any(), any())).thenReturn(Map.of());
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
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Energia", false), org.assertj.core.groups.Tuple.tuple("Água", true));
        assertThat(r).allMatch(i -> i.tipo() == TipoItem.CONTA && i.valor() != null);
    }

    @Test
    void umaFaturaPorCartaoNoDiaDeVencimentoDoCadastro() {
        UUID nubank = UUID.randomUUID();
        UUID inter = UUID.randomUUID();
        UUID zerado = UUID.randomUUID();
        when(compras.totaisDosCartoesComVencimento(7L, YearMonth.of(2027, 2), YearMonth.of(2027, 2))).thenReturn(Map.of(
                YearMonth.of(2027, 2), List.of(
                        new TotalDoCartao(inter, "INTER", 5, new BigDecimal("80.00")),
                        new TotalDoCartao(nubank, "NUBANK", 31, new BigDecimal("1500.00")),
                        new TotalDoCartao(zerado, "ESTORNADO", 10, BigDecimal.ZERO))));
        when(faturas.mesesPagos(7L, YearMonth.of(2027, 2), YearMonth.of(2027, 2))).thenReturn(Set.of());

        List<ItemAgenda> r = fontes.faturas(7L, LocalDate.of(2027, 2, 6), LocalDate.of(2027, 2, 28));

        assertThat(r).singleElement().satisfies(f -> {
            assertThat(f.titulo()).isEqualTo("Fatura NUBANK");
            assertThat(f.data()).isEqualTo(LocalDate.of(2027, 2, 28));
            assertThat(f.valor()).isEqualByComparingTo("1500.00");
            assertThat(f.chave()).isEqualTo("fatura:" + nubank + ":2027-02");
            assertThat(f.concluido()).isFalse();
        });
    }

    @Test
    void faturaPagaDoMesMarcaOsCartoesComoConcluidos() {
        when(compras.totaisDosCartoesComVencimento(7L, YearMonth.of(2026, 12), YearMonth.of(2026, 12))).thenReturn(Map.of(
                YearMonth.of(2026, 12), List.of(new TotalDoCartao(UUID.randomUUID(), "NUBANK", 10, new BigDecimal("50.00")))));
        when(faturas.mesesPagos(7L, YearMonth.of(2026, 12), YearMonth.of(2026, 12))).thenReturn(Set.of(YearMonth.of(2026, 12)));

        assertThat(fontes.faturas(7L, DE, ATE)).singleElement().satisfies(f -> assertThat(f.concluido()).isTrue());
    }

    @Test
    void variosMesesSaoLidosNumaConsultaSoESoOMesPagoFicaConcluido() {
        UUID nubank = UUID.randomUUID();
        when(compras.totaisDosCartoesComVencimento(7L, YearMonth.of(2026, 12), YearMonth.of(2027, 1))).thenReturn(new java.util.TreeMap<>(Map.of(
                YearMonth.of(2026, 12), List.of(new TotalDoCartao(nubank, "NUBANK", 10, new BigDecimal("50.00"))),
                YearMonth.of(2027, 1), List.of(new TotalDoCartao(nubank, "NUBANK", 10, new BigDecimal("70.00"))))));
        when(faturas.mesesPagos(7L, YearMonth.of(2026, 12), YearMonth.of(2027, 1))).thenReturn(Set.of(YearMonth.of(2026, 12)));

        assertThat(fontes.faturas(7L, DE, LocalDate.of(2027, 1, 31)))
                .extracting(ItemAgenda::data, ItemAgenda::concluido)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(LocalDate.of(2026, 12, 10), true),
                        org.assertj.core.groups.Tuple.tuple(LocalDate.of(2027, 1, 10), false));
        verify(compras, times(1)).totaisDosCartoesComVencimento(anyLong(), any(), any());
    }

    @Test
    void semCartaoComVencimentoNaoTemFatura() {
        assertThat(fontes.faturas(7L, DE, ATE)).isEmpty();
        verifyNoInteractions(faturas);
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
}

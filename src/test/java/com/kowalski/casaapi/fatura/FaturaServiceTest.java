package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import com.kowalski.casaapi.compra.CartaoService;
import com.kowalski.casaapi.compra.CompraService;
import com.kowalski.casaapi.compra.FaturaPagaDoCartao;
import com.kowalski.casaapi.compra.TotalDoCartaoNoMes;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FaturaServiceTest {

    private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
    private static final LocalDate DEZ = LocalDate.of(2026, 12, 1);
    private static final LocalDate FEV = LocalDate.of(2027, 2, 1);
    private static final UUID AZUL = UUID.randomUUID();
    private static final UUID VERDE = UUID.randomUUID();
    private static final SituacaoDaFaturaInput PAGA = new SituacaoDaFaturaInput(true, LocalDate.of(2026, 11, 10));

    private final CompraService compras = mock(CompraService.class);
    private final CartaoService cartoes = mock(CartaoService.class);
    private final FaturaService service = new FaturaService(compras, cartoes, new UsuarioLogado());

    @AfterEach
    void sair() {
        Login.sair();
    }

    private static TotalDoCartaoNoMes total(LocalDate mes, UUID cartao, String nome, Integer dia, String valor) {
        return new TotalDoCartaoNoMes(mes.getYear(), mes.getMonthValue(), cartao, nome, dia, new BigDecimal(valor));
    }

    private void parcelas(LocalDate de, LocalDate ate, TotalDoCartaoNoMes... totais) {
        when(compras.totaisDosCartoes(Login.ANA_ID, YearMonth.from(de), YearMonth.from(ate))).thenReturn(List.of(totais));
    }

    @Test
    void umaLinhaPorCartaoEMesComVencimentoETotal() {
        parcelas(FEV, FEV, total(FEV, AZUL, "AZUL", 31, "1500.00"), total(FEV, VERDE, "VERDE", 5, "-20.00"));

        assertThat(service.doPeriodo(Login.ANA_ID, FEV, FEV)).containsExactly(
                new FaturaResponse(AZUL, "AZUL", "2027-02", LocalDate.of(2027, 2, 28), new BigDecimal("1500.00"), false, null),
                new FaturaResponse(VERDE, "VERDE", "2027-02", LocalDate.of(2027, 2, 5), new BigDecimal("-20.00"), false, null));
    }

    @Test
    void cartaoSemDiaTemVencimentoNulo() {
        parcelas(NOV, NOV, total(NOV, AZUL, "AZUL", null, "10.00"));

        assertThat(service.doPeriodo(Login.ANA_ID, NOV, NOV)).singleElement()
                .satisfies(f -> assertThat(f.vencimento()).isNull());
    }

    @Test
    void faturaMarcadaNoCartaoVemPagaComAData() {
        parcelas(NOV, DEZ, total(NOV, AZUL, "AZUL", 10, "10.00"), total(NOV, VERDE, "VERDE", 10, "20.00"),
                total(DEZ, AZUL, "AZUL", 10, "30.00"));
        when(cartoes.pagamentos(Set.of(AZUL, VERDE), NOV, DEZ))
                .thenReturn(Map.of(new FaturaPagaDoCartao.Id(AZUL, NOV), LocalDate.of(2026, 11, 9)));

        assertThat(service.doPeriodo(Login.ANA_ID, NOV, DEZ))
                .extracting(FaturaResponse::cartao, FaturaResponse::competencia, FaturaResponse::paga, FaturaResponse::dataPagamento)
                .containsExactly(tuple("AZUL", "2026-11", true, LocalDate.of(2026, 11, 9)),
                        tuple("VERDE", "2026-11", false, null), tuple("AZUL", "2026-12", false, null));
    }

    @Test
    void semParcelasDevolveListaVaziaSemConsultarPagamentos() {
        parcelas(NOV, NOV);

        assertThat(service.doPeriodo(Login.ANA_ID, NOV, NOV)).isEmpty();
        verify(compras).totaisDosCartoes(Login.ANA_ID, YearMonth.of(2026, 11), YearMonth.of(2026, 11));
        verifyNoInteractions(cartoes);
    }

    @Test
    void periodoInvertidoEhRecusado() {
        assertThatThrownBy(() -> service.doPeriodo(Login.ANA_ID, DEZ, NOV))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O fim do período deve ser depois do início");
    }

    @Test
    void periodoDe36MesesPassaEAcimaDissoEhRecusado() {
        service.doPeriodo(Login.ANA_ID, NOV, NOV.plusMonths(35));

        assertThatThrownBy(() -> service.doPeriodo(Login.ANA_ID, NOV, NOV.plusMonths(36)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Consulte no máximo 36 meses por vez");
        verify(compras, times(1)).totaisDosCartoes(any(), any(), any());
    }

    @Test
    void semPessoaEhRecusado() {
        assertThatThrownBy(() -> service.doPeriodo(null, NOV, NOV))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A pessoa é obrigatória");
    }

    @Test
    void adminMarcaCartaoSemTerCompra() {
        Login.comoAdmin();
        var situacao = new SituacaoDaFatura(2026, 11, true, LocalDate.of(2026, 11, 10));
        when(cartoes.marcarFatura(AZUL, NOV, PAGA)).thenReturn(situacao);

        assertThat(service.marcar(AZUL, NOV, PAGA)).isEqualTo(situacao);
    }

    @Test
    void usuarioComumMarcaCartaoEmQueTemParcela() {
        Login.comoAna();
        var situacao = new SituacaoDaFatura(2026, 11, true, LocalDate.of(2026, 11, 10));
        when(compras.temParcelaNoCartao(Login.ANA_ID, AZUL, YearMonth.of(2026, 11))).thenReturn(true);
        when(cartoes.marcarFatura(AZUL, NOV, PAGA)).thenReturn(situacao);

        assertThat(service.marcar(AZUL, NOV, PAGA)).isEqualTo(situacao);
    }

    @Test
    void usuarioComumEmCartaoSemParcelaNoMesRecebe404() {
        Login.comoAna();

        assertThatThrownBy(() -> service.marcar(AZUL, NOV, PAGA))
                .isInstanceOf(RecursoNaoEncontradoException.class).hasMessage("Fatura não encontrada");
        verifyNoInteractions(cartoes);
    }
}

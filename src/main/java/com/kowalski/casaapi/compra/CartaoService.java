package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.Competencias;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoResponse;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaDoCartao;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaEmAberto;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartaoService {

    private static final int MESES_PARA_TRAS = 12;

    private final TipoLancamentoRepository cartoes;
    private final CompraRepository compras;
    private final CompraParcelaRepository parcelas;
    private final FaturaPagaDoCartaoRepository pagamentos;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public List<CartaoResponse> listar() {
        Map<UUID, Long> quantidades = compras.quantidadePorCartao().stream()
                .collect(Collectors.toMap(ComprasDoCartao::cartao, ComprasDoCartao::quantidade));
        return cartoes.findAllByOrderByNomeAsc().stream()
                .map(c -> new CartaoResponse(c.getId(), c.getNome(), c.getDiaFechamento(), c.getDiaVencimento(), quantidades.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FaturaDoCartao> faturas(UUID id) {
        buscar(id);
        Map<YearMonth, LocalDate> pagas = pagamentos.findAllByIdCartaoId(id).stream()
                .collect(Collectors.toMap(p -> YearMonth.from(p.getId().competencia()), FaturaPagaDoCartao::getDataPagamento));
        return FaturaDoCartao.agrupar(parcelas.parcelasDoCartao(id), pagas);
    }

    @Transactional(readOnly = true)
    public List<FaturaEmAberto> faturasEmAberto() {
        LocalDate inicio = Competencias.atual(relogio).minusMonths(MESES_PARA_TRAS);
        Set<FaturaPagaDoCartao.Id> pagas = pagamentos.findAllByIdCompetenciaGreaterThanEqual(inicio).stream()
                .map(FaturaPagaDoCartao::getId)
                .collect(Collectors.toSet());
        Map<UUID, TotalDoCartaoNoMes> maisAntigas = parcelas.totaisDeTodosOsCartoesDesde(inicio).stream()
                .filter(t -> t.total().signum() > 0)
                .filter(t -> !pagas.contains(new FaturaPagaDoCartao.Id(t.cartaoId(), t.competencia().atDay(1))))
                .collect(Collectors.toMap(TotalDoCartaoNoMes::cartaoId, Function.identity(), (maisAntiga, _) -> maisAntiga));
        return maisAntigas.values().stream().map(FaturaEmAberto::de).toList();
    }

    @Transactional(readOnly = true)
    public Map<FaturaPagaDoCartao.Id, LocalDate> pagamentos(Collection<UUID> ids, LocalDate de, LocalDate ate) {
        return pagamentos.findAllByIdCartaoIdInAndIdCompetenciaBetween(ids, de, ate).stream()
                .collect(Collectors.toMap(FaturaPagaDoCartao::getId, FaturaPagaDoCartao::getDataPagamento));
    }

    @Transactional
    public SituacaoDaFatura marcarFatura(UUID id, LocalDate competencia, SituacaoDaFaturaInput dados) {
        buscar(id);
        var chave = new FaturaPagaDoCartao.Id(id, competencia);
        if (!dados.paga()) {
            pagamentos.deleteById(chave);
            return SituacaoDaFatura.naoPaga(competencia);
        }
        LocalDate pagaEm = Objects.requireNonNullElse(dados.dataPagamento(), LocalDate.now(relogio));
        pagamentos.save(new FaturaPagaDoCartao(chave, pagaEm));
        return SituacaoDaFatura.paga(competencia, pagaEm);
    }

    @Transactional
    public CartaoResponse criar(CartaoInput dados) {
        if (cartoes.existsByNomeIgnoreCase(dados.nome())) throw new RegraDeNegocioException("Já existe um cartão com esse nome");
        return resposta(cartoes.save(TipoLancamento.novo(dados.nome(), dados.diaFechamento(), dados.diaVencimento())));
    }

    @Transactional
    public CartaoResponse atualizar(UUID id, CartaoInput dados) {
        TipoLancamento c = buscar(id);
        if (cartoes.existsByNomeIgnoreCaseAndIdNot(dados.nome(), id)) throw new RegraDeNegocioException("Já existe um cartão com esse nome");
        c.alterar(dados.nome(), dados.diaFechamento(), dados.diaVencimento());
        return resposta(c);
    }

    @Transactional
    public void excluir(UUID id) {
        TipoLancamento c = buscar(id);
        long usadas = compras.countByTipoLancamentoId(id);
        if (usadas > 0)
            throw new RegraDeNegocioException("O cartão tem " + usadas + (usadas == 1 ? " compra" : " compras") + " e não pode ser excluído");
        cartoes.delete(c);
    }

    private TipoLancamento buscar(UUID id) {
        return cartoes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Cartão não encontrado"));
    }

    private CartaoResponse resposta(TipoLancamento c) {
        return new CartaoResponse(c.getId(), c.getNome(), c.getDiaFechamento(), c.getDiaVencimento(), compras.countByTipoLancamentoId(c.getId()));
    }
}

package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoResponse;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaDoCartao;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartaoService {

    static final int TAMANHO_MAXIMO_NOME = 60;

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
                .map(c -> new CartaoResponse(c.getId(), c.getNome(), c.getDiaVencimento(), quantidades.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FaturaDoCartao> faturas(UUID id) {
        buscar(id);
        Map<YearMonth, LocalDate> pagas = pagamentos.findAllByIdCartaoId(id).stream()
                .collect(Collectors.toMap(p -> YearMonth.from(p.getId().competencia()), FaturaPagaDoCartao::getDataPagamento));
        return FaturaDoCartao.agrupar(parcelas.parcelasDoCartao(id), pagas);
    }

    @Transactional
    public SituacaoDaFatura marcarFatura(UUID id, LocalDate competencia, SituacaoDaFaturaInput dados) {
        if (dados == null || dados.paga() == null) throw new IllegalArgumentException("Informe se a fatura está paga");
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
        String nome = nomeValido(dados);
        if (cartoes.existsByNomeIgnoreCase(nome)) throw new IllegalArgumentException("Já existe um cartão com esse nome");
        TipoLancamento c = new TipoLancamento();
        c.setNome(nome);
        c.setDiaVencimento(diaValido(dados.diaVencimento()));
        return resposta(cartoes.save(c));
    }

    @Transactional
    public CartaoResponse atualizar(UUID id, CartaoInput dados) {
        TipoLancamento c = buscar(id);
        String nome = nomeValido(dados);
        if (cartoes.existsByNomeIgnoreCaseAndIdNot(nome, id)) throw new IllegalArgumentException("Já existe um cartão com esse nome");
        c.setNome(nome);
        c.setDiaVencimento(diaValido(dados.diaVencimento()));
        return resposta(c);
    }

    @Transactional
    public void excluir(UUID id) {
        TipoLancamento c = buscar(id);
        long usadas = compras.countByTipoLancamentoId(id);
        if (usadas > 0)
            throw new IllegalArgumentException("O cartão tem " + usadas + (usadas == 1 ? " compra" : " compras") + " e não pode ser excluído");
        cartoes.delete(c);
    }

    private TipoLancamento buscar(UUID id) {
        return cartoes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Cartão não encontrado"));
    }

    private CartaoResponse resposta(TipoLancamento c) {
        return new CartaoResponse(c.getId(), c.getNome(), c.getDiaVencimento(), compras.countByTipoLancamentoId(c.getId()));
    }

    private static String nomeValido(CartaoInput dados) {
        if (dados == null || dados.nome() == null || dados.nome().isBlank()) throw new IllegalArgumentException("Informe o nome do cartão");
        String nome = dados.nome().strip();
        if (nome.length() > TAMANHO_MAXIMO_NOME)
            throw new IllegalArgumentException("O nome pode ter até " + TAMANHO_MAXIMO_NOME + " caracteres");
        return nome;
    }

    private static Integer diaValido(Integer dia) {
        if (dia != null && (dia < 1 || dia > 31)) throw new IllegalArgumentException("O dia de vencimento vai de 1 a 31");
        return dia;
    }
}

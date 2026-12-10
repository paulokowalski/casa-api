package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.categoria.CategoriaService;
import com.kowalski.casaapi.comum.Competencias;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompraService {

    private static final String CARTAO_TODOS = "TODOS";
    static final int MAX_MESES_PERIODO = 36;

    private final CompraRepository compraRepository;
    private final TipoLancamentoRepository tipoLancamentoRepository;
    private final CategoriaService categoriaService;
    private final CompraParcelaRepository compraParcelaRepository;
    private final PessoaService pessoaService;
    private final UsuarioLogado usuarioLogado;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public Map<YearMonth, List<TotalDoCartao>> totaisDosCartoesComVencimento(Long pessoaId, YearMonth de, YearMonth ate) {
        return compraParcelaRepository.totaisPorCartaoEMesComVencimento(pessoaId, de.atDay(1), ate.plusMonths(1).atDay(1)).stream()
                .collect(Collectors.groupingBy(TotalDoCartaoNoMes::competencia, TreeMap::new,
                        Collectors.mapping(TotalDoCartaoNoMes::doCartao, Collectors.toList())));
    }

    @Transactional(readOnly = true)
    public List<CompraRegistroResponse> buscarTodos(String pessoa, String cartao) {
        String nome = StringUtils.hasText(pessoa)
                ? usuarioLogado.nomePessoa(pessoa.trim())
                : (usuarioLogado.isAdmin() ? null : usuarioLogado.atual().getNome().trim());
        String cartaoFiltro = StringUtils.hasText(cartao) && !CARTAO_TODOS.equalsIgnoreCase(cartao.trim()) ? cartao.trim() : null;

        if (nome == null && cartaoFiltro == null) return compraRepository.listarRegistros();
        if (nome == null) return compraRepository.listarRegistrosDoCartao(cartaoFiltro);
        if (cartaoFiltro == null) return compraRepository.listarRegistrosDaPessoa(nome);
        return compraRepository.listarRegistrosDaPessoaECartao(nome, cartaoFiltro);
    }

    @Transactional(readOnly = true)
    public CompraResponse buscarPorMesENome(String ano, String mes, String pessoa, String cartao, String ultimaParcelaSelecionado) {
        Assert.hasText(ano, "O ano é obrigatório");
        Assert.hasText(mes, "O mês é obrigatório");
        Assert.hasText(pessoa, "A pessoa é obrigatória");
        Assert.hasText(cartao, "O cartão é obrigatório");

        LocalDate inicio = Competencias.de(ano, mes);
        return CompraResponse.de(buscarParcelas(inicio, inicio.plusMonths(1), pessoa, cartao), ultimaParcelaSelecionado);
    }

    @Transactional(readOnly = true)
    public CompraResponse buscarPorPeriodo(String de, String ate, String pessoa, String cartao) {
        Assert.hasText(pessoa, "A pessoa é obrigatória");
        LocalDate inicio = Competencias.parse(de, "de");
        LocalDate fim = Competencias.parse(ate, "ate");
        Assert.isTrue(!fim.isBefore(inicio), "O mês final deve ser igual ou posterior ao inicial");
        Assert.isTrue(Competencias.mesesEntre(inicio, fim) < MAX_MESES_PERIODO,
                "O período pode ter no máximo " + MAX_MESES_PERIODO + " meses");

        return CompraResponse.de(buscarParcelas(inicio, fim.plusMonths(1), pessoa, cartao), CARTAO_TODOS);
    }

    @Transactional
    public void salvar(CompraInput input) {
        validar(input);
        List<CompraInput> porPessoa = input.dividirEntrePessoas();
        if (porPessoa.stream().noneMatch(parte -> usuarioLogado.podeAcessarNome(parte.nomePessoaCompra()))) {
            throw new AccessDeniedException("Você só pode cadastrar compras das quais faz parte");
        }
        Pessoa cadastradaPor = pessoaService.porId(usuarioLogado.atual().getPessoaId())
                .orElseThrow(() -> new AccessDeniedException("Faça login para continuar"));
        UUID divisaoId = porPessoa.size() > 1 ? UUID.randomUUID() : null;
        List<DadosDaCompra> compras = porPessoa.stream().map(this::dadosDe).toList();
        compras.forEach(dados -> compraRepository.save(Compra.nova(dados, LocalDateTime.now(relogio), cadastradaPor, divisaoId)));
    }

    @Transactional
    public void editar(UUID id, CompraInput input) {
        validar(input);
        Assert.isTrue(input.dividirEntrePessoas().size() == 1, "Na edição a compra é de uma pessoa só");
        Compra compra = buscarDoUsuarioParaAlterar(id);
        if (!UsuarioLogado.mesmoNome(input.nomePessoaCompra(), compra.getPessoa().getNome())) {
            usuarioLogado.nomePessoa(input.nomePessoaCompra());
        }
        DadosDaCompra dados = dadosDe(input);

        compraParcelaRepository.apagarParcelasDaCompra(compra.getId());
        compra.alterar(dados);
        compraRepository.save(compra);
    }

    @Transactional
    public void remover(UUID id) {
        Assert.notNull(id, "O ID da compra é obrigatório");
        Compra compra = buscarDoUsuarioParaAlterar(id);
        if (compra.getDivisaoId() != null && compra.foiCadastradaPor(usuarioLogado.atual().getPessoaId())) {
            compraRepository.deleteAll(compraRepository.findByDivisaoId(compra.getDivisaoId()));
            return;
        }
        compraRepository.delete(compra);
    }

    private static void validar(CompraInput input) {
        Assert.notNull(input, "Os dados da compra são obrigatórios");
        input.validar();
    }

    private DadosDaCompra dadosDe(CompraInput input) {
        return input.paraDados(pessoaService.buscarPorNome(input.nomePessoaCompra()), buscarCartao(input.tipoLancamentoId()), categoriaService.buscar(input.categoriaId()));
    }

    private TipoLancamento buscarCartao(UUID id) {
        return tipoLancamentoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Tipo Lançamento com uuid: " + id + " não encontrado!"));
    }

    private Compra buscarDoUsuarioParaAlterar(UUID id) {
        return compraRepository.buscarParaAlterar(id)
                .filter(c -> usuarioLogado.podeAcessar(c.getPessoa().getId())
                        || c.foiCadastradaPor(usuarioLogado.atual().getPessoaId()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Compra não encontrada"));
    }

    private List<CompraParcela> buscarParcelas(LocalDate inicio, LocalDate fim, String pessoa, String cartao) {
        if (StringUtils.hasText(cartao) && !CARTAO_TODOS.equalsIgnoreCase(cartao)) {
            return compraParcelaRepository.buscarPorPeriodoECartao(inicio, fim, pessoa, cartao);
        }
        return compraParcelaRepository.buscarPorPeriodo(inicio, fim, pessoa);
    }
}

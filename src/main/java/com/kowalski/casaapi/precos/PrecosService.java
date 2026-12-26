package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.AnuncioGuardado;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.Numeros;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.Robo;
import com.kowalski.casaapi.precos.PrecosDtos.FaixaDePrecos;
import com.kowalski.casaapi.precos.PrecosDtos.PainelPrecos;
import com.kowalski.casaapi.precos.PrecosDtos.PalavraDoAnuncio;
import com.kowalski.casaapi.precos.PrecosDtos.PrecosApagados;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoResponse;
import com.kowalski.casaapi.precos.PrecosDtos.Resumo;
import com.kowalski.casaapi.precos.PrecosDtos.Vigia;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PrecosService {

    private static final String INDISPONIVEL = "Histórico de preços indisponível (Postgres)";
    static final int DIAS_POR_BUSCA = 31;
    static final double INTERVALO_PADRAO_HORAS = 3;
    static final Duration FOLGA = Duration.ofMinutes(30);
    static final int BUSCAS_PARA_A_MEDIA = 8;
    static final Duration VALIDADE_MINIMA = Duration.ofHours(24);
    static final int INTERVALOS_DE_VALIDADE = 4;
    static final int DIAS_DA_RESPOSTA = 30;
    static final int DIAS_DA_SUGESTAO_DE_ALVO = 90;

    private final ProdutoMonitoradoRepository produtos;
    private final HistoricoDePrecosRepository historico;
    private final CompraDeProdutoRepository compras;
    private final Clock relogio;

    public PainelPrecos painel(int diasPedidos) {
        int dias = Math.max(0, diasPedidos);
        boolean porBusca = dias > 0 && dias <= DIAS_POR_BUSCA;
        try {
            var robo = historico.robo();
            Instant validoDesde = Instant.now(relogio).minus(validadeDoPreco(robo.orElse(null)));
            Map<Long, Numeros> numeros = historico.numeros();
            Map<Long, Integer> falhas = historico.falhasSeguidas();
            Map<Long, FaixaDePrecos> trintaDias = faixasDosUltimos(DIAS_DA_RESPOSTA);
            Map<Long, FaixaDePrecos> noventaDias = faixasDosUltimos(DIAS_DA_SUGESTAO_DE_ALVO);
            var pontos = historico.pontos(dias, porBusca);
            Map<Long, Vigia> vigias = compras.vigias(LocalDate.now(relogio));
            List<ProdutoResponse> lista = produtos.findAllByOrderByAtivoDescNomeAsc().stream()
                    .map(p -> ProdutoResponse.de(p, falhas.getOrDefault(p.getId(), 0),
                            resumo(numeros.get(p.getId()), validoDesde, trintaDias.get(p.getId()),
                                    noventaDias.get(p.getId())), pontos.getOrDefault(p.getId(), List.of()),
                            vigias.get(p.getId())))
                    .toList();
            return new PainelPrecos(robo.map(Robo::sincronizadoEm).orElse(null),
                    robo.map(Robo::intervaloHoras).orElse(null),
                    desatualizado(robo.orElse(null), Instant.now(relogio)), dias, porBusca ? "busca" : "dia",
                    BUSCAS_PARA_A_MEDIA, lista, historico.alertas());
        } catch (DataAccessException e) {
            throw new ServicoIndisponivelException(INDISPONIVEL, e);
        }
    }

    @Transactional
    public ProdutoResponse criar(ProdutoInput dados) {
        garantirNomeLivre(dados.nome(), null);
        var produto = produtos.save(ProdutoMonitorado.novo(dados, Instant.now(relogio)));
        return ProdutoResponse.semHistorico(produto);
    }

    @Transactional
    public ProdutoResponse atualizar(long id, ProdutoInput dados) {
        var produto = buscar(id);
        garantirNomeLivre(dados.nome(), id);
        if (!produto.buscaIgualA(dados)) historico.esquecerEstado(id);
        produto.atualizar(dados, Instant.now(relogio));
        if (!produto.isAtivo()) compras.encerrarVigia(id);
        return ProdutoResponse.semHistorico(produto);
    }

    @Transactional
    public void remover(long id) {
        var produto = buscar(id);
        compras.encerrarVigia(id);
        produtos.delete(produto);
    }

    @Transactional
    public ProdutoResponse definirAtivo(long id, boolean ativo) {
        var produto = buscar(id);
        produto.definirAtivo(ativo, Instant.now(relogio));
        if (!ativo) compras.encerrarVigia(id);
        return ProdutoResponse.semHistorico(produto);
    }

    public List<PalavraDoAnuncio> palavrasDoAnuncio(long id, String titulo) {
        try {
            var produto = buscar(id);
            var anuncios = historico.anuncios(id);
            if (anuncios.stream().noneMatch(a -> a.tituloLimpo().equals(titulo))) {
                throw new RecursoNaoEncontradoException("Anúncio não encontrado neste produto");
            }
            return FiltroDeTitulo.palavras(titulo).stream()
                    .filter(palavra -> !produto.usaNaBusca(palavra))
                    .map(palavra -> oQueSairia(palavra, anuncios))
                    .toList();
        } catch (DataAccessException e) {
            throw new ServicoIndisponivelException(INDISPONIVEL, e);
        }
    }

    @Transactional
    public PrecosApagados proibirPalavra(long id, String digitada) {
        var produto = buscar(id);
        var palavras = FiltroDeTitulo.palavras(digitada);
        String palavra = FiltroDeTitulo.normalizarTitulo(digitada);
        Regra.exigir(palavras.equals(List.of(palavra)), "Escolha uma palavra só, com pelo menos 2 letras");
        Regra.exigir(!produto.usaNaBusca(palavra),
                "\"" + palavra + "\" faz parte da busca deste produto e não pode ser proibida");
        var titulos = historico.anuncios(id).stream().filter(a -> a.contem(palavra)).map(AnuncioGuardado::titulo).toList();
        Regra.exigir(!titulos.isEmpty(), "Nenhum anúncio guardado tem \"" + palavra + "\"");
        produto.proibir(palavra, Instant.now(relogio));
        historico.esquecerEstado(id);
        return new PrecosApagados(historico.apagarAnuncios(id, titulos));
    }

    private static PalavraDoAnuncio oQueSairia(String palavra, List<AnuncioGuardado> anuncios) {
        var comAPalavra = anuncios.stream().filter(a -> a.contem(palavra)).toList();
        return new PalavraDoAnuncio(palavra, comAPalavra.stream().mapToLong(AnuncioGuardado::precos).sum(),
                comAPalavra.stream().map(AnuncioGuardado::tituloLimpo).distinct().sorted().toList());
    }

    static Resumo resumo(Numeros n, Instant validoDesde, FaixaDePrecos trintaDias, FaixaDePrecos noventaDias) {
        if (n == null) return null;
        BigDecimal media = n.buscasDaMedia() >= BUSCAS_PARA_A_MEDIA ? n.media30Dias() : null;
        boolean recente = !n.ultimo().em().toInstant().isBefore(validoDesde);
        return new Resumo(n.ultimo(), n.minimo(), n.maximo(), media, n.buscasDaMedia(), n.buscas(), n.fontes(), recente,
                trintaDias, noventaDias);
    }

    private Map<Long, FaixaDePrecos> faixasDosUltimos(int dias) {
        return historico.faixas(LocalDate.now(relogio).minusDays(dias - 1L).atStartOfDay(relogio.getZone()));
    }

    static Duration validadeDoPreco(Robo robo) {
        Duration intervalos = Duration.ofMinutes(Math.round(intervaloHoras(robo) * INTERVALOS_DE_VALIDADE * 60));
        return intervalos.compareTo(VALIDADE_MINIMA) > 0 ? intervalos : VALIDADE_MINIMA;
    }

    private static double intervaloHoras(Robo robo) {
        return robo != null && robo.intervaloHoras() > 0 ? robo.intervaloHoras() : INTERVALO_PADRAO_HORAS;
    }

    static boolean desatualizado(Robo robo, Instant agora) {
        if (robo == null || robo.sincronizadoEm() == null) return true;
        Duration validade = Duration.ofMinutes(Math.round(intervaloHoras(robo) * 2 * 60)).plus(FOLGA);
        return robo.sincronizadoEm().toInstant().isBefore(agora.minus(validade));
    }

    private ProdutoMonitorado buscar(long id) {
        return produtos.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto " + id + " não encontrado"));
    }

    private void garantirNomeLivre(String nome, Long id) {
        String limpo = nome.strip().replaceAll("\\s+", " ");
        boolean emUso = id == null ? produtos.existsByNomeIgnoreCase(limpo) : produtos.existsByNomeIgnoreCaseAndIdNot(limpo, id);
        if (emUso) {
            throw new RegraDeNegocioException("Já existe um produto chamado \"" + nome.strip() + "\"");
        }
    }
}

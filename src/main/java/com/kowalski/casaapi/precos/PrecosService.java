package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.precos.HistoricoDePrecosRepository.Robo;
import com.kowalski.casaapi.precos.PrecosDtos.PainelPrecos;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoResponse;
import com.kowalski.casaapi.precos.PrecosDtos.Resumo;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PrecosService {

    static final int DIAS_POR_BUSCA = 31;
    static final double INTERVALO_PADRAO_HORAS = 3;
    static final Duration FOLGA = Duration.ofMinutes(30);

    private final ProdutoMonitoradoRepository produtos;
    private final HistoricoDePrecosRepository historico;
    private final Clock relogio;

    public PainelPrecos painel(int diasPedidos) {
        int dias = Math.max(0, diasPedidos);
        boolean porBusca = dias > 0 && dias <= DIAS_POR_BUSCA;
        try {
            var robo = historico.robo();
            Map<Long, Resumo> resumos = historico.resumos();
            var pontos = historico.pontos(dias, porBusca);
            List<ProdutoResponse> lista = produtos.findAllByOrderByAtivoDescNomeAsc().stream()
                    .map(p -> ProdutoResponse.de(p, resumos.get(p.getId()), pontos.getOrDefault(p.getId(), List.of())))
                    .toList();
            return new PainelPrecos(robo.map(Robo::sincronizadoEm).orElse(null),
                    robo.map(Robo::intervaloHoras).orElse(null),
                    desatualizado(robo.orElse(null), Instant.now(relogio)), dias, porBusca ? "busca" : "dia",
                    lista, historico.alertas());
        } catch (DataAccessException e) {
            throw new ServicoIndisponivelException("Histórico de preços indisponível (Postgres)", e);
        }
    }

    @Transactional
    public ProdutoResponse criar(ProdutoInput dados) {
        garantirNomeLivre(dados.nome(), null);
        var produto = produtos.save(ProdutoMonitorado.novo(dados, Instant.now(relogio)));
        return ProdutoResponse.de(produto, null, List.of());
    }

    @Transactional
    public ProdutoResponse atualizar(long id, ProdutoInput dados) {
        var produto = buscar(id);
        garantirNomeLivre(dados.nome(), id);
        produto.atualizar(dados, Instant.now(relogio));
        return ProdutoResponse.de(produto, null, List.of());
    }

    @Transactional
    public void remover(long id) {
        produtos.delete(buscar(id));
    }

    static boolean desatualizado(Robo robo, Instant agora) {
        if (robo == null || robo.sincronizadoEm() == null) return true;
        double horas = robo.intervaloHoras() > 0 ? robo.intervaloHoras() : INTERVALO_PADRAO_HORAS;
        Duration validade = Duration.ofMinutes(Math.round(horas * 2 * 60)).plus(FOLGA);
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

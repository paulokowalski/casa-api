package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.precos.CompraDeProdutoRepository.NovaCompra;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ComprasDeProdutoService {

    private final CompraDeProdutoRepository compras;
    private final HistoricoDePrecosRepository historico;
    private final PrecosService precos;
    private final UsuarioLogado usuarioLogado;
    private final Clock relogio;

    public List<CompraDeProduto> listar() {
        try {
            return compras.todas();
        } catch (DataAccessException e) {
            throw new ServicoIndisponivelException("Produtos comprados indisponíveis (Postgres)", e);
        }
    }

    @Transactional
    public CompraDeProduto registrar(NovaCompraDeProdutoInput in) {
        CompraDeProdutoInput dados = in.compra();
        LocalDate hoje = LocalDate.now(relogio);
        dados.conferir(hoje);
        Regra.exigir(!in.vigiar() || !dados.fimDaVigia().isBefore(hoje),
                "A compra tem mais de " + CompraDeProdutoInput.DIAS_DE_VIGIA + " dias: a vigia já teria acabado");
        String produto = precos.definirAtivo(in.produtoId(), in.vigiar()).nome();
        compras.encerrarVigia(in.produtoId());
        Long id = compras.inserir(new NovaCompra(in.produtoId(), produto, dados,
                mediaDaEpoca(in.produtoId(), dados.compradoEm()), usuarioLogado.atual().getPessoaId(),
                in.vigiar() ? dados.fimDaVigia() : null));
        return existente(id);
    }

    @Transactional
    public CompraDeProduto atualizar(long id, CompraDeProdutoInput dados) {
        CompraDeProduto antes = existente(id);
        LocalDate hoje = LocalDate.now(relogio);
        boolean mesmoDia = dados.compradoEm().equals(antes.compradoEm());
        if (!mesmoDia) dados.conferir(hoje);
        BigDecimal media = mesmoDia ? antes.mediaDaEpoca() : mediaDaEpoca(antes.produtoId(), dados.compradoEm());
        compras.atualizar(id, dados, media, antes.vigiarAte() == null ? null : dados.fimDaVigia());
        compras.pausarVigiasVencidas(hoje, relogio.instant());
        return existente(id);
    }

    @Transactional
    public void desfazer(long id) {
        if (!compras.remover(id)) throw naoEncontrada(id);
    }

    @Scheduled(cron = "0 5 * * * *", zone = "America/Sao_Paulo")
    public void pausarVigiasVencidas() {
        try {
            int pausados = compras.pausarVigiasVencidas(LocalDate.now(relogio), relogio.instant());
            if (pausados > 0) log.info("Preços: fim da vigia de {} produto(s) comprado(s)", pausados);
        } catch (DataAccessException e) {
            log.warn("Preços: falha ao encerrar as vigias vencidas ({})", e.getClass().getSimpleName());
        }
    }

    private BigDecimal mediaDaEpoca(Long produtoId, LocalDate dia) {
        if (produtoId == null) return null;
        return historico.media(produtoId, dia.minusDays(PrecosService.DIAS_DA_RESPOSTA - 1L).atStartOfDay(relogio.getZone()),
                dia.plusDays(1).atStartOfDay(relogio.getZone()), PrecosService.BUSCAS_PARA_A_MEDIA).orElse(null);
    }

    private CompraDeProduto existente(long id) {
        return compras.buscar(id).orElseThrow(() -> naoEncontrada(id));
    }

    private static RecursoNaoEncontradoException naoEncontrada(long id) {
        return new RecursoNaoEncontradoException("Compra " + id + " não encontrada");
    }
}

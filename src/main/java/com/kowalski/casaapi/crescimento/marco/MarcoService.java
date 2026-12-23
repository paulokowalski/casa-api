package com.kowalski.casaapi.crescimento.marco;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.marco.CatalogoMarcos.Faixa;
import com.kowalski.casaapi.crescimento.marco.CatalogoMarcos.Marco;
import com.kowalski.casaapi.crescimento.marco.MarcoDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class MarcoService {

    static final double DIAS_MES = 30.4375;
    static final String AVISO = "Cada criança tem seu ritmo. Os marcos indicam o que costuma acontecer em cada fase; se algo de uma fase que "
            + "já passou ainda não aconteceu, converse com o pediatra na próxima consulta.";

    private final MarcoAtingidoRepository repositorio;
    private final CriancaService criancas;
    private final AcessoFamilia acesso;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public MarcosResponse marcos(UUID criancaId) {
        Crianca c = criancas.carregar(criancaId, false);
        return montar(c, repositorio.findByCriancaId(criancaId), LocalDate.now(relogio));
    }

    @Transactional
    public MarcoResponse marcar(UUID criancaId, String marcoId, MarcoInput dados) {
        Crianca c = criancas.carregar(criancaId, true);
        Marco marco = CatalogoMarcos.marco(marcoId).orElseThrow(() -> new NaoEncontradoException("Marco desconhecido: " + marcoId));
        LocalDate informada = dados == null ? null : dados.atingidoEm();
        if (informada != null && informada.isBefore(c.getNascimento())) throw new RegraDeNegocioException("A data é anterior ao nascimento");
        String nota = dados == null || dados.nota() == null || dados.nota().isBlank() ? null : dados.nota();
        Optional<MarcoAtingido> existente = repositorio.findByCriancaIdAndMarcoId(criancaId, marcoId);
        LocalDate data = informada != null ? informada
                : existente.isPresent() ? existente.get().getAtingidoEm() : LocalDate.now(relogio);
        MarcoAtingido m = existente.orElseGet(() -> MarcoAtingido.novo(criancaId, marcoId, acesso.usuarioId(), relogio.instant()));
        m.marcar(data, nota, relogio.instant());
        repositorio.save(m);
        return new MarcoResponse(marco.id(), marco.area(), marco.texto(), SituacaoMarco.ATINGIDO, data,
                data == null ? null : Idade.texto(c.getNascimento(), data), nota);
    }

    @Transactional
    public MarcosResponse marcarFase(UUID criancaId, String faixaId) {
        Crianca c = criancas.carregar(criancaId, true);
        Faixa faixa = CatalogoMarcos.faixa(faixaId).orElseThrow(() -> new NaoEncontradoException("Fase desconhecida: " + faixaId));
        LocalDate hoje = LocalDate.now(relogio);
        if (situacaoDaFaixa(CatalogoMarcos.FAIXAS.indexOf(faixa), indiceDaFaseAtual(c, hoje)) != SituacaoFaixa.PASSADA)
            throw new RegraDeNegocioException("Só dá para marcar de uma vez uma fase que já passou");
        List<MarcoAtingido> registrados = repositorio.findByCriancaId(criancaId);
        Set<String> marcados = registrados.stream().map(MarcoAtingido::getMarcoId).collect(Collectors.toSet());
        Instant agora = relogio.instant();
        List<MarcoAtingido> novos = CatalogoMarcos.MARCOS.stream()
                .filter(m -> m.faixaId().equals(faixa.id()) && !marcados.contains(m.id()))
                .map(m -> MarcoAtingido.novo(criancaId, m.id(), acesso.usuarioId(), agora))
                .toList();
        novos.forEach(m -> m.marcarSemData(agora));
        repositorio.saveAll(novos);
        return montar(c, Stream.concat(registrados.stream(), novos.stream()).toList(), hoje);
    }

    @Transactional
    public void desmarcar(UUID criancaId, String marcoId) {
        criancas.carregar(criancaId, true);
        repositorio.findByCriancaIdAndMarcoId(criancaId, marcoId).ifPresent(repositorio::delete);
    }

    static int idadeDias(Crianca c, LocalDate hoje) {
        return Idade.diasCurva(c, hoje);
    }

    static MarcosResponse montar(Crianca c, List<MarcoAtingido> registrados, LocalDate hoje) {
        Map<String, MarcoAtingido> porId = registrados.stream().collect(Collectors.toMap(MarcoAtingido::getMarcoId, m -> m, (a, b) -> a));
        int dias = idadeDias(c, hoje);
        Optional<Faixa> atual = faseAtual(dias);
        int iAtual = indiceDaFaseAtual(c, hoje);
        int atencao = 0;
        List<FaixaResponse> faixas = new ArrayList<>();
        for (int i = 0; i < CatalogoMarcos.FAIXAS.size(); i++) {
            Faixa f = CatalogoMarcos.FAIXAS.get(i);
            SituacaoFaixa sf = situacaoDaFaixa(i, iAtual);
            List<MarcoResponse> ms = new ArrayList<>();
            int feitos = 0;
            for (Marco m : CatalogoMarcos.MARCOS) {
                if (!m.faixaId().equals(f.id())) continue;
                MarcoAtingido r = porId.get(m.id());
                SituacaoMarco sm = r != null ? SituacaoMarco.ATINGIDO : sf == SituacaoFaixa.PASSADA ? SituacaoMarco.ATENCAO
                        : sf == SituacaoFaixa.ATUAL ? SituacaoMarco.ESPERADO : SituacaoMarco.FUTURO;
                if (r != null) feitos++;
                if (sm == SituacaoMarco.ATENCAO) atencao++;
                LocalDate atingidoEm = r == null ? null : r.getAtingidoEm();
                ms.add(new MarcoResponse(m.id(), m.area(), m.texto(), sm, atingidoEm,
                        atingidoEm == null ? null : Idade.texto(c.getNascimento(), atingidoEm), r == null ? null : r.getNota()));
            }
            faixas.add(new FaixaResponse(f.id(), f.nome(), f.inicioMeses(), f.fimMeses(), sf, f.brincadeiras(), feitos, ms.size(), ms));
        }
        return new MarcosResponse(CatalogoMarcos.VERSAO, CatalogoMarcos.FONTE, dias, Idade.diasCorrigidos(c, hoje) != null,
                atual.map(Faixa::id).orElse(null), atencao, AVISO, faixas);
    }

    private static Optional<Faixa> faseAtual(int dias) {
        return CatalogoMarcos.faixaDaIdade(Math.max(0, dias) / DIAS_MES);
    }

    private static int indiceDaFaseAtual(Crianca c, LocalDate hoje) {
        return faseAtual(idadeDias(c, hoje)).map(CatalogoMarcos.FAIXAS::indexOf).orElse(CatalogoMarcos.FAIXAS.size());
    }

    private static SituacaoFaixa situacaoDaFaixa(int indice, int indiceAtual) {
        if (indice < indiceAtual) return SituacaoFaixa.PASSADA;
        if (indice == indiceAtual) return SituacaoFaixa.ATUAL;
        return indice == indiceAtual + 1 ? SituacaoFaixa.PROXIMA : SituacaoFaixa.FUTURA;
    }
}

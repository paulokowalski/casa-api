package com.kowalski.casaapi.crescimento.vacina;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.vacina.CatalogoVacinas.Dose;
import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class VacinaService {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final VacinaAplicadaRepository repositorio;
    private final CriancaService criancas;
    private final AcessoFamilia acesso;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public VacinasResponse vacinas(UUID criancaId) {
        Crianca c = criancas.carregar(criancaId, false);
        return montar(c, repositorio.findByCriancaId(criancaId), LocalDate.now(relogio));
    }

    @Transactional
    public DoseResponse aplicar(UUID criancaId, String vacinaId, VacinaInput dados) {
        Crianca c = criancas.carregar(criancaId, true);
        Dose dose = CatalogoVacinas.dose(vacinaId).orElseThrow(() -> new NaoEncontradoException("Vacina desconhecida: " + vacinaId));
        VacinaAplicada v = gravar(c, vacinaId, null, dados == null ? null : dados.aplicadaEm(), dados == null ? null : dados.lote(),
                dados == null ? null : dados.local());
        List<VacinaAplicada> aplicadas = Stream.concat(Stream.of(v), repositorio.findByCriancaId(criancaId).stream()).toList();
        return new CalculoDasDoses(c.getNascimento(), aplicadas, LocalDate.now(relogio)).dose(dose);
    }

    @Transactional
    public ExtraResponse aplicarExtra(UUID criancaId, VacinaExtraInput dados) {
        Crianca c = criancas.carregar(criancaId, true);
        String nome = dados.nome();
        byte[] b = new byte[5];
        ALEATORIO.nextBytes(b);
        VacinaAplicada v = gravar(c, CalculoDasDoses.PREFIXO_EXTRA + HexFormat.of().formatHex(b), nome, dados.aplicadaEm(), dados.lote(), dados.local());
        return extra(v);
    }

    @Transactional
    public void remover(UUID criancaId, String vacinaId) {
        criancas.carregar(criancaId, true);
        VacinaAplicada v = repositorio.findByCriancaIdAndVacinaId(criancaId, vacinaId)
                .orElseThrow(() -> new NaoEncontradoException("Esta vacina não está registrada"));
        repositorio.delete(v);
    }

    private VacinaAplicada gravar(Crianca c, String vacinaId, String nome, LocalDate data, String lote, String local) {
        LocalDate hoje = LocalDate.now(relogio);
        if (data == null) data = hoje;
        if (data.isBefore(c.getNascimento())) throw new RegraDeNegocioException("A data é anterior ao nascimento");
        VacinaAplicada v = repositorio.findByCriancaIdAndVacinaId(c.getId(), vacinaId)
                .orElseGet(() -> VacinaAplicada.nova(c.getId(), vacinaId, acesso.usuarioId(), relogio.instant()));
        v.registrarAplicacao(nome, data, lote, local, relogio.instant());
        return repositorio.save(v);
    }

    public static VacinasResponse montar(Crianca c, List<VacinaAplicada> aplicadas, LocalDate hoje) {
        Map<Integer, List<DoseResponse>> porIdade = new CalculoDasDoses(c.getNascimento(), aplicadas, hoje).todas().stream()
                .collect(Collectors.groupingBy(DoseResponse::idadeMeses, TreeMap::new, Collectors.toList()));
        List<GrupoResponse> grupos = new ArrayList<>();
        int feitas = 0, pendentes = 0;
        LocalDate proxima = null;
        for (var e : porIdade.entrySet()) {
            int ok = 0;
            for (DoseResponse d : e.getValue()) {
                if (d.situacao() == SituacaoVacina.APLICADA) ok++;
                else if (d.situacao() == SituacaoVacina.TOMAR_AGORA || d.situacao() == SituacaoVacina.ATRASADA) pendentes++;
                if (d.situacao() != SituacaoVacina.APLICADA && d.situacao() != SituacaoVacina.PRAZO_ENCERRADO && !d.aguardaAnterior()
                        && (proxima == null || d.dataPrevista().isBefore(proxima))) proxima = d.dataPrevista();
            }
            feitas += ok;
            grupos.add(new GrupoResponse(e.getKey(), rotulo(e.getKey()), c.getNascimento().plusMonths(e.getKey()), ok, e.getValue().size(), e.getValue()));
        }
        List<ExtraResponse> extras = aplicadas.stream().filter(v -> v.getVacinaId().startsWith(CalculoDasDoses.PREFIXO_EXTRA))
                .sorted(Comparator.comparing(VacinaAplicada::getAplicadaEm)).map(VacinaService::extra).toList();
        return new VacinasResponse(CatalogoVacinas.VERSAO, CatalogoVacinas.AVISO, feitas, CatalogoVacinas.DOSES.size(), pendentes,
                proxima, grupos, extras);
    }

    static String rotulo(int meses) {
        if (meses == 0) return "Ao nascer";
        if (meses < 12) return meses + (meses == 1 ? " mês" : " meses");
        if (meses % 12 == 0) return meses / 12 + (meses == 12 ? " ano" : " anos");
        return meses + " meses";
    }

    private static ExtraResponse extra(VacinaAplicada v) {
        return new ExtraResponse(v.getVacinaId(), v.getNome(), v.getAplicadaEm(), v.getLote(), v.getLocal());
    }
}

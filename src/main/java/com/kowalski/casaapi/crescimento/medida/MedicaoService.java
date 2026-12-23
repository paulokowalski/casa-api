package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaMarcadaRepository;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.medida.MedidaDtos.*;
import com.kowalski.casaapi.crescimento.oms.Indicador;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MedicaoService {

    private final MedicaoRepository medicoes;
    private final CriancaService criancas;
    private final AcessoFamilia acesso;
    private final AvaliacaoCrescimento avaliacao;
    private final Clock relogio;
    private final ConsultaMarcadaRepository consultas;

    @Transactional
    public Optional<Medicao> gravarDoRegistro(Crianca c, UUID medicaoId, LocalDate data, Double pesoKg, Double comprimentoCm, Double perimetroCm) {
        Medicao m = medicaoId == null ? null : medicoes.findById(medicaoId).filter(x -> x.getCriancaId().equals(c.getId())).orElse(null);
        if (pesoKg == null && comprimentoCm == null && perimetroCm == null) {
            if (m != null) medicoes.delete(m);
            return Optional.empty();
        }
        Instant agora = relogio.instant();
        if (m == null) m = Medicao.nova(c.getId(), acesso.usuarioId(), agora);
        aplicar(c, m, new MedicaoInput(data, pesoKg, comprimentoCm, perimetroCm, m.getObservacao()), agora);
        return Optional.of(medicoes.save(m));
    }

    @Transactional
    public void excluirDoRegistro(UUID medicaoId) {
        if (medicaoId != null) medicoes.findById(medicaoId).ifPresent(medicoes::delete);
    }

    public MedicaoResponse resposta(Crianca c, Medicao m) {
        return avaliacao.resposta(c, m);
    }

    @Transactional(readOnly = true)
    public List<MedicaoResponse> listar(UUID criancaId) {
        Crianca c = criancas.carregar(criancaId, false);
        return medicoes.findByCriancaIdOrderByDataAscCriadoEmAsc(criancaId).stream()
                .sorted(Comparator.comparing(Medicao::getData).thenComparing(Medicao::getCriadoEm).reversed())
                .map(m -> avaliacao.resposta(c, m)).toList();
    }

    @Transactional
    public MedicaoResponse criar(UUID criancaId, MedicaoInput dados) {
        Crianca c = criancas.carregar(criancaId, true);
        Instant agora = relogio.instant();
        Medicao m = Medicao.nova(criancaId, acesso.usuarioId(), agora);
        aplicar(c, m, dados, agora);
        return avaliacao.resposta(c, medicoes.save(m));
    }

    @Transactional
    public MedicaoResponse atualizar(UUID criancaId, UUID id, MedicaoInput dados) {
        Crianca c = criancas.carregar(criancaId, true);
        Medicao m = daCrianca(criancaId, id);
        aplicar(c, m, dados, relogio.instant());
        return avaliacao.resposta(c, medicoes.save(m));
    }

    @Transactional
    public void excluir(UUID criancaId, UUID id) {
        criancas.carregar(criancaId, true);
        medicoes.delete(daCrianca(criancaId, id));
    }

    @Transactional(readOnly = true)
    public ResumoResponse resumo(UUID criancaId) {
        Crianca c = criancas.carregar(criancaId, false);
        LocalDate hoje = LocalDate.now(relogio);
        return avaliacao.resumo(c, medicoes.findByCriancaIdOrderByDataAscCriadoEmAsc(criancaId), hoje,
                consultas.findByCriancaIdAndRegistroIdIsNullOrderByDataAscHoraAsc(criancaId));
    }

    @Transactional(readOnly = true)
    public CurvaResponse curva(UUID criancaId, Indicador indicador) {
        Crianca c = criancas.carregar(criancaId, false);
        return avaliacao.curva(c, indicador, medicoes.findByCriancaIdOrderByDataAscCriadoEmAsc(criancaId), LocalDate.now(relogio));
    }

    private Medicao daCrianca(UUID criancaId, UUID id) {
        return medicoes.findById(id).filter(m -> m.getCriancaId().equals(criancaId))
                .orElseThrow(() -> new NaoEncontradoException("Medição não encontrada"));
    }

    private void aplicar(Crianca c, Medicao m, MedicaoInput d, Instant agora) {
        if (d.data().isBefore(c.getNascimento())) throw new RegraDeNegocioException("A data é anterior ao nascimento");
        m.registrar(d.data(), d.pesoKg(), d.comprimentoCm(), d.perimetroCm(), d.observacao(), agora);
    }
}

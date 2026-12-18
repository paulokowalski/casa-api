package com.kowalski.casaapi.orcamento;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.pessoa.PessoaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class OrcamentoCartaoService {

    private final OrcamentoCartaoMensalRepository orcamentoRepository;
    private final PessoaService pessoaService;

    @Transactional(readOnly = true)
    public OrcamentoCartaoResponse obter(Long pessoaId, LocalDate competencia) {
        Regra.exigirInformado(pessoaId, "A pessoa é obrigatória");
        return orcamentoRepository
                .findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(pessoaId, competencia)
                .filter(OrcamentoCartaoMensal::temValor)
                .map(orcamento -> OrcamentoCartaoResponse.de(competencia, orcamento))
                .or(() -> pessoaService.orcamentoCartaoDoCadastro(pessoaId)
                        .map(base -> OrcamentoCartaoResponse.doCadastro(competencia, base)))
                .orElse(OrcamentoCartaoResponse.semValor(competencia));
    }

    @Transactional
    public OrcamentoCartaoResponse salvar(Long pessoaId, LocalDate competencia, OrcamentoCartaoInput input) {
        Regra.exigirInformado(pessoaId, "A pessoa é obrigatória");
        pessoaService.garantirQueExiste(pessoaId);
        var valor = input == null || input.semValorProprio() ? BigDecimal.ZERO : input.valor();
        orcamentoRepository.save(new OrcamentoCartaoMensal(new OrcamentoCartaoMensal.Id(pessoaId, competencia), valor));
        return obter(pessoaId, competencia);
    }
}

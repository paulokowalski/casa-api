package com.kowalski.casaapi.renda;

import com.kowalski.casaapi.pessoa.PessoaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class RendaService {

    private final RendaMensalRepository rendaRepository;
    private final PessoaService pessoaService;

    @Transactional(readOnly = true)
    public RendaResponse obter(Long pessoaId, LocalDate competencia) {
        Assert.notNull(pessoaId, "A pessoa é obrigatória");
        return rendaRepository
                .findFirstByIdPessoaIdAndIdCompetenciaLessThanEqualOrderByIdCompetenciaDesc(pessoaId, competencia)
                .filter(renda -> renda.getValor().signum() > 0)
                .map(renda -> RendaResponse.de(competencia, renda))
                .or(() -> pessoaService.rendaDoCadastro(pessoaId).map(base -> RendaResponse.doCadastro(competencia, base)))
                .orElse(RendaResponse.semValor(competencia));
    }

    @Transactional
    public RendaResponse salvar(Long pessoaId, LocalDate competencia, RendaInput input) {
        Assert.notNull(pessoaId, "A pessoa é obrigatória");
        pessoaService.garantirQueExiste(pessoaId);
        var id = new RendaMensal.Id(pessoaId, competencia);
        var valor = input == null || input.semValorProprio() ? BigDecimal.ZERO : input.valor();
        rendaRepository.save(new RendaMensal(id, valor));
        return obter(pessoaId, competencia);
    }
}

package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.pessoa.PessoaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FaturaService {

    private final FaturaPagaRepository faturaRepository;
    private final PessoaService pessoaService;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public FaturaResponse obter(Long pessoaId, LocalDate competencia) {
        Regra.exigirInformado(pessoaId, "A pessoa é obrigatória");
        return faturaRepository.findById(new FaturaPaga.Id(pessoaId, competencia))
                .map(paga -> FaturaResponse.paga(competencia, paga.getDataPagamento()))
                .orElse(FaturaResponse.naoPaga(competencia));
    }

    @Transactional(readOnly = true)
    public Set<YearMonth> mesesPagos(Long pessoaId, YearMonth de, YearMonth ate) {
        Regra.exigirInformado(pessoaId, "A pessoa é obrigatória");
        return faturaRepository.findByIdPessoaIdAndIdCompetenciaBetween(pessoaId, de.atDay(1), ate.atDay(1)).stream()
                .map(paga -> YearMonth.from(paga.getId().competencia()))
                .collect(Collectors.toSet());
    }

    @Transactional
    public FaturaResponse salvar(Long pessoaId, LocalDate competencia, FaturaInput input) {
        Regra.exigirInformado(pessoaId, "A pessoa é obrigatória");
        pessoaService.garantirQueExiste(pessoaId);
        var id = new FaturaPaga.Id(pessoaId, competencia);
        if (input.paga()) {
            faturaRepository.save(new FaturaPaga(id, Objects.requireNonNullElse(input.dataPagamento(), LocalDate.now(relogio))));
        } else {
            faturaRepository.deleteById(id);
        }
        return obter(pessoaId, competencia);
    }
}

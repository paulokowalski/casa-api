package com.kowalski.casaapi.despesa;

import com.kowalski.casaapi.comum.Regra;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class DespesaService {

    private final DespesaRepository despesaRepository;

    @Transactional(readOnly = true)
    public DespesaAnualResponse buscarDespesasAnuais(String ano, String pessoa) {
        Regra.exigirTexto(ano, "O ano não pode estar vazio");
        Regra.exigirTexto(pessoa, "O nome da pessoa não pode estar vazio");
        Regra.exigir(ano.matches("\\d{4}"), "O ano deve ter 4 dígitos");
        String nome = pessoa.toUpperCase(Locale.ROOT);

        Map<String, DespesaResponse> despesasPorMes = new TreeMap<>();
        despesaRepository.totaisPorMes(nome, Integer.parseInt(ano))
                .forEach(t -> despesasPorMes.put("%02d".formatted(t.mes()), t.resposta()));
        return new DespesaAnualResponse(nome, ano, despesasPorMes);
    }
}

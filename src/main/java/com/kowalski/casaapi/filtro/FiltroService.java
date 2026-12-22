package com.kowalski.casaapi.filtro;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FiltroService {

    private final FiltroRepository filtroRepository;

    public List<FiltroResponse> buscarCategorias() {
        return filtroRepository.categorias();
    }

    public List<FiltroResponse> buscarAnos(Long donoId) {
        return filtroRepository.anos(donoId);
    }

    public List<FiltroResponse> buscarMeses(String ano, Long donoId) {
        return filtroRepository.meses(ano, donoId);
    }

    public List<FiltroResponse> buscarPessoas(String ano, String mes) {
        return filtroRepository.pessoas(ano, mes);
    }

    public List<FiltroResponse> buscarCartoes(String ano, String mes, String pessoa) {
        return filtroRepository.cartoes(ano, mes, pessoa);
    }

    public List<TipoDeLancamentoResponse> buscarTiposDeLancamentos() {
        return filtroRepository.tiposDeLancamento();
    }
}

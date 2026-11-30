package com.kowalski.casaapi.carro;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CarroService {

    private final CarroRepository carroRepository;

    @Transactional(readOnly = true)
    public List<CarroResponse> historico(String codigoFipe) {
        return carroRepository.historicoDoVeiculo(codigoFipe);
    }

    @Transactional(readOnly = true)
    public List<ValorRegistrado> historicoDos(Collection<String> codigosFipe) {
        if (codigosFipe.isEmpty()) return List.of();
        return carroRepository.historicoDosVeiculos(codigosFipe);
    }

    @Transactional
    public boolean registrar(ValorFipeDoMes valor) {
        return carroRepository.registrarSeNovo(valor.codigoVeiculo(), valor.anoModelo(), valor.mesReferencia(), valor.combustivel(),
                valor.marca(), valor.modelo(), valor.ano(), valor.valor()) > 0;
    }
}

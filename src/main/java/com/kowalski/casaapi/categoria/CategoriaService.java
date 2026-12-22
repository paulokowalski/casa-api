package com.kowalski.casaapi.categoria;

import com.kowalski.casaapi.categoria.CategoriaDtos.CategoriaResponse;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;

    @Transactional(readOnly = true)
    public Categorias buscar(UUID id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria com uuid: " + id + " não encontrado!"));
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {
        return categoriaRepository.findAllByOrderByNome().stream().map(CategoriaResponse::de).toList();
    }

    @Transactional
    public CategoriaResponse classificar(UUID id, GrupoDeOrcamento grupo) {
        Categorias categoria = buscar(id);
        categoria.classificar(grupo);
        return CategoriaResponse.de(categoria);
    }
}

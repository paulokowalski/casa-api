package com.kowalski.casaapi.categoria;

import com.kowalski.casaapi.categoria.CategoriaDtos.CategoriaResponse;
import com.kowalski.casaapi.categoria.CategoriaDtos.GrupoInput;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = CategoriaController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
public class CategoriaController implements CategoriaControllerDoc {

    public static final String CAMINHO = "/v1/categorias";

    private final CategoriaService service;

    @Override
    @GetMapping
    public List<CategoriaResponse> listar() {
        return service.listar();
    }

    @Override
    @PutMapping("/{id}/grupo")
    public CategoriaResponse classificar(@PathVariable UUID id, @RequestBody GrupoInput dados) {
        return service.classificar(id, dados.grupo());
    }
}

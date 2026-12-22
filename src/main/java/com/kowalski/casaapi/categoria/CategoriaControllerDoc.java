package com.kowalski.casaapi.categoria;

import com.kowalski.casaapi.categoria.CategoriaDtos.CategoriaResponse;
import com.kowalski.casaapi.categoria.CategoriaDtos.GrupoInput;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;
import java.util.UUID;

@Tag(name = "Categorias", description = "Categorias das contas e compras e o grupo de cada uma no orçamento")
interface CategoriaControllerDoc {

    @Operation(summary = "Categorias", description = "Em ordem de nome, com o grupo na regra 50/30/20.")
    List<CategoriaResponse> listar();

    @Operation(summary = "Classificar categoria na regra 50/30/20",
            description = "Só administrador. Sem grupo, a categoria volta a ficar sem classificação.")
    CategoriaResponse classificar(UUID id, GrupoInput dados);
}

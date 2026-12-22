package com.kowalski.casaapi.categoria;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public final class CategoriaDtos {

    private CategoriaDtos() {
    }

    @Schema(description = "Categoria das contas e das compras")
    public record CategoriaResponse(UUID id,
                                    @Schema(example = "Mercado") String nome,
                                    @Schema(description = "Grupo na regra 50/30/20; vazio = sem classificação", example = "ESSENCIAL")
                                    GrupoDeOrcamento grupo) {

        static CategoriaResponse de(Categorias categoria) {
            return new CategoriaResponse(categoria.getId(), categoria.getNome(), categoria.getGrupoOrcamento());
        }
    }

    @Schema(description = "Classificação da categoria na regra 50/30/20")
    public record GrupoInput(@Schema(description = "Vazio = sem classificação", example = "ESSENCIAL") GrupoDeOrcamento grupo) {
    }
}

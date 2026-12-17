package com.kowalski.casaapi.crescimento.familia;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class FamiliaDtos {

    private static final String MEMBRO_INCOMPLETO = "Informe o usuário e o papel";

    private FamiliaDtos() {
    }

    @Schema(description = "Dados para criar uma família")
    public record NovaFamilia(@NotBlank(message = "Informe o nome da família")
                              @Size(max = 80, message = "O nome da família pode ter até {max} caracteres")
                              @Schema(example = "Família Silva") String nome) {

        public NovaFamilia {
            if (nome != null) nome = nome.strip();
        }
    }

    @Schema(description = "Família de que o usuário faz parte")
    public record FamiliaResponse(UUID id, String nome,
                                  @Schema(description = "Papel do usuário logado nesta família") PapelFamilia meuPapel,
                                  List<MembroResponse> membros) {
    }

    @Schema(description = "Membro da família")
    public record MembroResponse(Long usuarioId, @Schema(description = "Nome no sistema de login") String nome,
                                 PapelFamilia papel, Instant desde) {
    }

    @Schema(description = "Adicionar ou alterar um membro")
    public record NovoMembro(@NotNull(message = MEMBRO_INCOMPLETO) @Schema(description = "Id do usuário no sistema de login", example = "2") Long usuarioId,
                             @NotNull(message = MEMBRO_INCOMPLETO) @Schema(example = "LEITOR") PapelFamilia papel) {
    }
}

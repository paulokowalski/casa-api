package com.kowalski.casaapi.crescimento.familia;

import com.kowalski.casaapi.crescimento.familia.FamiliaDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

@Tag(name = "Crescimento: famílias", description = "Famílias e quem pode ver ou alterar os dados das crianças")
interface FamiliaControllerDoc {

    @Operation(summary = "Famílias do usuário logado", description = "Lista vazia quando o usuário ainda não faz parte de nenhuma.")
    List<FamiliaResponse> minhas();

    @Operation(summary = "Criar família", description = "O usuário logado entra como responsável.")
    FamiliaResponse criar(@Valid NovaFamilia dados);

    @Operation(summary = "Adicionar membro ou trocar o papel", description = "Só responsáveis. LEITOR só vê os dados.")
    FamiliaResponse salvarMembro(UUID familiaId, @Valid NovoMembro dados);

    @Operation(summary = "Remover membro", description = "Responsáveis removem qualquer membro; qualquer membro pode sair.")
    void removerMembro(UUID familiaId, long usuarioId);
}

package com.kowalski.casaapi.crescimento.marco;

import com.kowalski.casaapi.crescimento.marco.MarcoDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;

@Tag(name = "Crescimento: marcos", description = "Marcos do desenvolvimento da Caderneta da Criança")
interface MarcoControllerDoc {

    @Operation(summary = "Marcos por faixa de idade", description = "Com a fase atual (idade corrigida para prematuros; nula depois dos 3 anos), o que já aconteceu, "
            + "o que merece atenção e brincadeiras para estimular.")
    MarcosResponse marcos(UUID criancaId);

    @Operation(summary = "Marcar como atingido", description = "Sem data, o marco novo usa hoje e o que já estava registrado mantém a data que tinha. Só responsáveis.")
    MarcoResponse marcar(UUID criancaId, String marcoId, @Valid MarcoInput dados);

    @Operation(summary = "Marcar a fase inteira", description = "Marca sem data os marcos que faltam de uma fase que já passou, para a "
            + "criança cadastrada mais velha. Devolve os marcos atualizados. Só responsáveis.")
    MarcosResponse marcarFase(UUID criancaId, String faixaId);

    @Operation(summary = "Desmarcar", description = "Só responsáveis.")
    void desmarcar(UUID criancaId, String marcoId);
}

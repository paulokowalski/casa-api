package com.kowalski.casaapi.crescimento.consulta;

import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

@Tag(name = "Crescimento: consultas", description = "Consultas marcadas e o que perguntar nelas")
interface ConsultaControllerDoc {

    @Operation(summary = "Consultas em aberto", description = "As marcadas que ainda não têm registro no diário, inclusive as que "
            + "já passaram, da mais antiga para a mais distante. A que foi registrada sai da lista.")
    List<ConsultaResponse> abertas(UUID criancaId);

    @Operation(summary = "Marcar consulta", description = "De hoje até 2 anos à frente, uma por dia e horário. Só responsáveis.")
    ConsultaResponse marcar(UUID criancaId, @Valid ConsultaInput dados);

    @Operation(summary = "Remarcar consulta", description = "Troca data, hora e profissional. Só responsáveis.")
    ConsultaResponse remarcar(UUID criancaId, UUID id, @Valid ConsultaInput dados);

    @Operation(summary = "Desmarcar consulta", description = "Também para a que passou e não aconteceu. Só responsáveis.")
    void desmarcar(UUID criancaId, UUID id);

    @Operation(summary = "Perguntas para a consulta", description = "Na ordem em que foram escritas, com as já feitas.")
    List<PerguntaResponse> perguntas(UUID criancaId);

    @Operation(summary = "Escrever pergunta", description = "Só responsáveis.")
    PerguntaResponse perguntar(UUID criancaId, @Valid PerguntaInput dados);

    @Operation(summary = "Alterar pergunta", description = "Troca o texto ou marca como já feita. Só responsáveis.")
    PerguntaResponse alterarPergunta(UUID criancaId, UUID id, @Valid PerguntaInput dados);

    @Operation(summary = "Excluir pergunta", description = "Só responsáveis.")
    void excluirPergunta(UUID criancaId, UUID id);
}

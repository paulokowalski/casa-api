package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.GoogleDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Agenda", description = "Agenda de cada usuário")
interface GoogleAgendaControllerDoc {

    @Operation(summary = "Ligação com o Google Agenda", description = "Se está conectado, com qual conta e quando sincronizou.")
    EstadoGoogle estado();

    @Operation(summary = "Começar a conectar", description = "Devolve o endereço do Google para autorizar. Depois de autorizar, "
            + "o navegador abre uma página de erro em 127.0.0.1: o endereço dela vai em /conexao/concluir.")
    InicioConexao iniciar();

    @Operation(summary = "Terminar de conectar", description = "Recebe o endereço da página 127.0.0.1 (ou só o código), guarda o "
            + "acesso cifrado e começa a primeira sincronização.")
    EstadoGoogle concluir(ConclusaoConexao dados);

    @Operation(summary = "Sincronizar agora", description = "Roda em segundo plano; sozinha ela roda a cada 10 minutos.")
    void sincronizar();

    @Operation(summary = "Desconectar", description = "Apaga a agenda \"Casa\" do Google, revoga o acesso e esquece os eventos trazidos.")
    void desconectar();
}

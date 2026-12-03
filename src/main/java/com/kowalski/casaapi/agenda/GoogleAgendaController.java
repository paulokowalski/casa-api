package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.GoogleDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/agenda/google", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Agenda", description = "Agenda de cada usuário")
public class GoogleAgendaController {

    private final ConexaoGoogle service;

    @GetMapping
    @Operation(summary = "Ligação com o Google Agenda", description = "Se está conectado, com qual conta e quando sincronizou.")
    public EstadoGoogle estado() {
        return service.estado();
    }

    @PostMapping("/conexao")
    @Operation(summary = "Começar a conectar", description = "Devolve o endereço do Google para autorizar. Depois de autorizar, "
            + "o navegador abre uma página de erro em 127.0.0.1: o endereço dela vai em /conexao/concluir.")
    public InicioConexao iniciar() {
        return service.iniciar();
    }

    @PostMapping("/conexao/concluir")
    @Operation(summary = "Terminar de conectar", description = "Recebe o endereço da página 127.0.0.1 (ou só o código), guarda o "
            + "acesso cifrado e começa a primeira sincronização.")
    public EstadoGoogle concluir(@RequestBody ConclusaoConexao dados) {
        return service.concluir(dados);
    }

    @PostMapping("/sincronizacao")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Sincronizar agora", description = "Roda em segundo plano; sozinha ela roda a cada 10 minutos.")
    public void sincronizar() {
        service.sincronizar();
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desconectar", description = "Apaga a agenda \"Casa\" do Google, revoga o acesso e esquece os eventos trazidos.")
    public void desconectar() {
        service.desconectar();
    }
}

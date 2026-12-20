package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.GoogleDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/agenda/google", produces = MediaType.APPLICATION_JSON_VALUE)
public class GoogleAgendaController implements GoogleAgendaControllerDoc {

    private final ConexaoGoogle service;

    @Override
    @GetMapping
    public EstadoGoogle estado() {
        return service.estado();
    }

    @Override
    @PostMapping("/conexao")
    public InicioConexao iniciar() {
        return service.iniciar();
    }

    @Override
    @PostMapping("/conexao/concluir")
    public EstadoGoogle concluir(@RequestBody ConclusaoConexao dados) {
        return service.concluir(dados);
    }

    @Override
    @PostMapping("/sincronizacao")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void sincronizar() {
        service.sincronizar();
    }

    @Override
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desconectar() {
        service.desconectar();
    }
}

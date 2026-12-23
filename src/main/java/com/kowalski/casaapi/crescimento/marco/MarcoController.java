package com.kowalski.casaapi.crescimento.marco;

import com.kowalski.casaapi.crescimento.marco.MarcoDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}/marcos", produces = MediaType.APPLICATION_JSON_VALUE)
public class MarcoController implements MarcoControllerDoc {

    private final MarcoService service;

    @Override
    @GetMapping
    public MarcosResponse marcos(@PathVariable UUID criancaId) {
        return service.marcos(criancaId);
    }

    @Override
    @PutMapping("/{marcoId}")
    public MarcoResponse marcar(@PathVariable UUID criancaId, @PathVariable String marcoId, @RequestBody(required = false) MarcoInput dados) {
        return service.marcar(criancaId, marcoId, dados);
    }

    @Override
    @PostMapping("/fases/{faixaId}")
    public MarcosResponse marcarFase(@PathVariable UUID criancaId, @PathVariable String faixaId) {
        return service.marcarFase(criancaId, faixaId);
    }

    @Override
    @DeleteMapping("/{marcoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desmarcar(@PathVariable UUID criancaId, @PathVariable String marcoId) {
        service.desmarcar(criancaId, marcoId);
    }
}

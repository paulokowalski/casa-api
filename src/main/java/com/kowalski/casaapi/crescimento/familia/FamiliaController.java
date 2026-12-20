package com.kowalski.casaapi.crescimento.familia;

import com.kowalski.casaapi.crescimento.familia.FamiliaDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/familias", produces = MediaType.APPLICATION_JSON_VALUE)
public class FamiliaController implements FamiliaControllerDoc {

    private final FamiliaService service;

    @Override
    @GetMapping
    public List<FamiliaResponse> minhas() {
        return service.minhas();
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FamiliaResponse criar(@RequestBody NovaFamilia dados) {
        return service.criar(dados);
    }

    @Override
    @PutMapping("/{familiaId}/membros")
    public FamiliaResponse salvarMembro(@PathVariable UUID familiaId, @RequestBody NovoMembro dados) {
        return service.salvarMembro(familiaId, dados);
    }

    @Override
    @DeleteMapping("/{familiaId}/membros/{usuarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerMembro(@PathVariable UUID familiaId, @PathVariable long usuarioId) {
        service.removerMembro(familiaId, usuarioId);
    }
}

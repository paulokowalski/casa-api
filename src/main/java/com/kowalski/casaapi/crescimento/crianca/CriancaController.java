package com.kowalski.casaapi.crescimento.crianca;

import com.kowalski.casaapi.crescimento.crianca.CriancaDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento", produces = MediaType.APPLICATION_JSON_VALUE)
public class CriancaController implements CriancaControllerDoc {

    private final CriancaService service;

    @Override
    @GetMapping("/familias/{familiaId}/criancas")
    public List<CriancaResponse> listar(@PathVariable UUID familiaId) {
        return service.listar(familiaId);
    }

    @Override
    @PostMapping("/familias/{familiaId}/criancas")
    @ResponseStatus(HttpStatus.CREATED)
    public CriancaResponse criar(@PathVariable UUID familiaId, @RequestBody CriancaInput dados) {
        return service.criar(familiaId, dados);
    }

    @Override
    @GetMapping("/criancas/{id}")
    public CriancaResponse buscar(@PathVariable UUID id) {
        return service.buscar(id);
    }

    @Override
    @PutMapping("/criancas/{id}")
    public CriancaResponse atualizar(@PathVariable UUID id, @RequestBody CriancaInput dados) {
        return service.atualizar(id, dados);
    }

    @Override
    @DeleteMapping("/criancas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }
}

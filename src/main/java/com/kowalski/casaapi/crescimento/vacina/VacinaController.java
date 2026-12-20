package com.kowalski.casaapi.crescimento.vacina;

import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}/vacinas", produces = MediaType.APPLICATION_JSON_VALUE)
public class VacinaController implements VacinaControllerDoc {

    private final VacinaService service;

    @Override
    @GetMapping
    public VacinasResponse vacinas(@PathVariable UUID criancaId) {
        return service.vacinas(criancaId);
    }

    @Override
    @PutMapping("/{vacinaId}")
    public DoseResponse aplicar(@PathVariable UUID criancaId, @PathVariable String vacinaId, @RequestBody(required = false) VacinaInput dados) {
        return service.aplicar(criancaId, vacinaId, dados);
    }

    @Override
    @PostMapping("/extras")
    @ResponseStatus(HttpStatus.CREATED)
    public ExtraResponse aplicarExtra(@PathVariable UUID criancaId, @RequestBody VacinaExtraInput dados) {
        return service.aplicarExtra(criancaId, dados);
    }

    @Override
    @DeleteMapping("/{vacinaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable UUID criancaId, @PathVariable String vacinaId) {
        service.remover(criancaId, vacinaId);
    }
}

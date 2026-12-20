package com.kowalski.casaapi.crescimento.agenda;

import com.kowalski.casaapi.crescimento.agenda.AgendaService.Compromisso;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}/agenda", produces = MediaType.APPLICATION_JSON_VALUE)
public class AgendaController implements AgendaControllerDoc {

    private final AgendaService service;

    @Override
    @GetMapping
    public List<Compromisso> agenda(@PathVariable UUID criancaId) {
        return service.agenda(criancaId);
    }
}

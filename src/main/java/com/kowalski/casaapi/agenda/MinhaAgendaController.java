package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/agenda", produces = MediaType.APPLICATION_JSON_VALUE)
public class MinhaAgendaController implements MinhaAgendaControllerDoc {

    private final MinhaAgendaService service;

    @Override
    @GetMapping
    public List<ItemAgenda> itens(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return service.itens(de, ate);
    }

    @Override
    @PostMapping("/compromissos")
    @ResponseStatus(HttpStatus.CREATED)
    public ItemAgenda criar(@RequestBody CompromissoInput dados) {
        return service.criar(dados);
    }

    @Override
    @GetMapping("/compromissos/{id}")
    public ItemAgenda buscar(@PathVariable UUID id) {
        return service.buscar(id);
    }

    @Override
    @PutMapping("/compromissos/{id}")
    public ItemAgenda atualizar(@PathVariable UUID id, @RequestBody CompromissoInput dados) {
        return service.atualizar(id, dados);
    }

    @Override
    @PostMapping("/compromissos/{id}/concluido")
    public ItemAgenda concluir(@PathVariable UUID id) {
        return service.marcarConcluido(id, true);
    }

    @Override
    @DeleteMapping("/compromissos/{id}/concluido")
    public ItemAgenda reabrir(@PathVariable UUID id) {
        return service.marcarConcluido(id, false);
    }

    @Override
    @DeleteMapping("/compromissos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }

    @Override
    @DeleteMapping("/compromissos/{id}/datas/{data}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pularData(@PathVariable UUID id, @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        service.pularData(id, data);
    }

    @Override
    @GetMapping("/configuracao")
    public ConfiguracaoAgenda configuracao() {
        return service.configuracao();
    }

    @Override
    @PutMapping("/configuracao")
    public ConfiguracaoAgenda salvarConfiguracao(@RequestBody ConfiguracaoInput dados) {
        return service.salvarConfiguracao(dados);
    }

    @Override
    @PostMapping("/configuracao/teste-telegram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void testarTelegram() {
        service.testarTelegram();
    }
}

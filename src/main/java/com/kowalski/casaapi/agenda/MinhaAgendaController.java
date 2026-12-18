package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@Tag(name = "Agenda", description = "Agenda de cada usuário: compromissos marcados, contas, fatura e Crescimento, com alertas no Telegram")
public class MinhaAgendaController {

    private final MinhaAgendaService service;

    @GetMapping
    @Operation(summary = "Minha agenda", description = "Itens do período (até 400 dias) do usuário logado: compromissos marcados, "
            + "vencimentos das contas, faturas dos cartões (no dia de vencimento do cadastro do cartão) e consultas, vacinas e "
            + "mêsversários das crianças das famílias dele.")
    public List<ItemAgenda> itens(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return service.itens(de, ate);
    }

    @PostMapping("/compromissos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Marcar compromisso")
    public ItemAgenda criar(@Valid @RequestBody CompromissoInput dados) {
        return service.criar(dados);
    }

    @GetMapping("/compromissos/{id}")
    @Operation(summary = "Compromisso")
    public ItemAgenda buscar(@PathVariable UUID id) {
        return service.buscar(id);
    }

    @PutMapping("/compromissos/{id}")
    @Operation(summary = "Alterar compromisso", description = "Mudar a data, a hora ou o alerta faz o alerta ser enviado de novo.")
    public ItemAgenda atualizar(@PathVariable UUID id, @Valid @RequestBody CompromissoInput dados) {
        return service.atualizar(id, dados);
    }

    @PostMapping("/compromissos/{id}/concluido")
    @Operation(summary = "Marcar como feito")
    public ItemAgenda concluir(@PathVariable UUID id) {
        return service.marcarConcluido(id, true);
    }

    @DeleteMapping("/compromissos/{id}/concluido")
    @Operation(summary = "Desfazer feito")
    public ItemAgenda reabrir(@PathVariable UUID id) {
        return service.marcarConcluido(id, false);
    }

    @DeleteMapping("/compromissos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir compromisso")
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }

    @GetMapping("/configuracao")
    @Operation(summary = "Minha configuração", description = "Chat do Telegram para os alertas.")
    public ConfiguracaoAgenda configuracao() {
        return service.configuracao();
    }

    @PutMapping("/configuracao")
    @Operation(summary = "Salvar configuração", description = "telegramChatId nulo ou vazio desliga os alertas.")
    public ConfiguracaoAgenda salvarConfiguracao(@RequestBody ConfiguracaoInput dados) {
        return service.salvarConfiguracao(dados);
    }

    @PostMapping("/configuracao/teste-telegram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Testar o Telegram", description = "Manda uma mensagem de teste para o chat configurado.")
    public void testarTelegram() {
        service.testarTelegram();
    }
}

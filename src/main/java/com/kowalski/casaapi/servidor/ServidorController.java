package com.kowalski.casaapi.servidor;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/servidor", produces = MediaType.APPLICATION_JSON_VALUE)
public class ServidorController implements ServidorControllerDoc {

    private static final int DIAS_PADRAO = 30;

    private final ServidorService servidorService;
    private final ProcessosService processosService;
    private final Clock relogio;

    @Override
    @GetMapping("/agora")
    public ServidorAgoraResponse agora() {
        return servidorService.agora();
    }

    @Override
    @GetMapping("/processos")
    public ServidorProcessosResponse processos() {
        return processosService.agora();
    }

    @Override
    @GetMapping("/host")
    public Map<String, Object> host() {
        return servidorService.host();
    }

    @Override
    @GetMapping("/eventos")
    public List<ServidorEventoResponse> eventos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return servidorService.eventos(de != null ? de : fim.minusDays(6), fim);
    }

    @Override
    @GetMapping("/discos/previsao")
    public List<ServidorPrevisaoDiscoResponse> previsaoDosDiscos() {
        return servidorService.previsaoDosDiscos();
    }

    @Override
    @GetMapping("/dia")
    public ServidorDiaResponse dia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return servidorService.dia(data != null ? data : LocalDate.now(relogio));
    }

    @Override
    @GetMapping("/dias")
    public List<ServidorResumoDiaResponse> dias(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return servidorService.dias(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }
}

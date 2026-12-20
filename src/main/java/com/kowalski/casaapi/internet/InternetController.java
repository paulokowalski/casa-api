package com.kowalski.casaapi.internet;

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
@RequestMapping(path = "/v1/servidor/internet", produces = MediaType.APPLICATION_JSON_VALUE)
public class InternetController implements InternetControllerDoc {

    private static final int DIAS_PADRAO = 30;

    private final InternetService internetService;
    private final Clock relogio;

    @Override
    @GetMapping
    public Map<String, Object> agora() {
        return internetService.agora();
    }

    @Override
    @GetMapping("/dia")
    public InternetResponse.Dia dia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return internetService.dia(data != null ? data : LocalDate.now(relogio));
    }

    @Override
    @GetMapping("/dias")
    public List<InternetResponse.ResumoDia> dias(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return internetService.dias(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }

    @Override
    @GetMapping("/velocidade")
    public List<InternetResponse.TesteVelocidade> velocidade(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return internetService.velocidade(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }
}

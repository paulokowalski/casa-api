package com.kowalski.casaapi.ventilacao;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = VentilacaoController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
public class VentilacaoController implements VentilacaoControllerDoc {

    public static final String CAMINHO = "/v1/servidor/ventilacao";
    private static final int DIAS_PADRAO = 30;

    private final VentilacaoService ventilacaoService;
    private final Clock relogio;

    @Override
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrar(@RequestBody VentilacaoResponse.Leitura leitura) {
        ventilacaoService.registrar(leitura);
    }

    @Override
    @GetMapping
    public VentilacaoResponse.Agora agora() {
        return ventilacaoService.agora();
    }

    @Override
    @GetMapping("/dia")
    public VentilacaoResponse.Dia dia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return ventilacaoService.dia(data != null ? data : LocalDate.now(relogio));
    }

    @Override
    @GetMapping("/dias")
    public List<VentilacaoResponse.ResumoDia> dias(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return ventilacaoService.dias(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }
}

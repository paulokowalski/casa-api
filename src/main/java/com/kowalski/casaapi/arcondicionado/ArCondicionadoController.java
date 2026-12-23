package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Agora;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ComSol;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Desligamento;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Dia;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Envio;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Horas;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.LimiteLigado;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.PotenciaNominal;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.ResumoDia;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
@RequestMapping(path = ArCondicionadoController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
public class ArCondicionadoController implements ArCondicionadoControllerDoc {

    public static final String CAMINHO = "/v1/ar-condicionado";
    private static final int DIAS_PADRAO = 30;

    private final ArCondicionadoService arCondicionadoService;
    private final ControleDoAr controleDoAr;
    private final ProgramacaoDoAr programacaoDoAr;
    private final Clock relogio;

    @Override
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrar(@RequestBody Envio envio) {
        arCondicionadoService.registrar(envio);
    }

    @Override
    @PutMapping(path = "/potencia-nominal", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void definirPotenciaNominal(@RequestBody PotenciaNominal etiqueta) {
        arCondicionadoService.definirPotenciaNominal(etiqueta.aparelho(), etiqueta.watts());
    }

    @Override
    @PostMapping(path = "/comando", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void comando(@RequestBody Comando comando) {
        controleDoAr.enviar(comando);
    }

    @Override
    @PutMapping(path = "/desligar-em", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desligarEm(@RequestBody Desligamento desligamento) {
        programacaoDoAr.desligarEm(desligamento.aparelho(), desligamento.horas());
    }

    @Override
    @PutMapping(path = "/limite-ligado", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void limiteLigado(@RequestBody LimiteLigado limite) {
        programacaoDoAr.limiteLigado(limite.aparelho(), limite.horas());
    }

    @Override
    @GetMapping
    public Agora agora() {
        return arCondicionadoService.agora();
    }

    @Override
    @GetMapping("/dia")
    public Dia dia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return arCondicionadoService.dia(data != null ? data : LocalDate.now(relogio));
    }

    @Override
    @GetMapping("/dias")
    public List<ResumoDia> dias(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return arCondicionadoService.dias(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }

    @Override
    @GetMapping("/horas")
    public List<Horas> horas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return arCondicionadoService.horas(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }

    @Override
    @GetMapping("/sol")
    public List<ComSol> sol(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now(relogio);
        return arCondicionadoService.sol(de != null ? de : fim.minusDays(DIAS_PADRAO - 1L), fim);
    }
}

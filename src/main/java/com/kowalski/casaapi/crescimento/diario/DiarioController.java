package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.diario.RegistroDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}", produces = MediaType.APPLICATION_JSON_VALUE)
public class DiarioController implements DiarioControllerDoc {

    private final RegistroService service;

    @Override
    @GetMapping("/linha-do-tempo")
    public LinhaDoTempoResponse linhaDoTempo(@PathVariable UUID criancaId,
                                             @RequestParam(required = false) TipoRegistro tipo,
                                             @RequestParam(defaultValue = "false") boolean soComFotos,
                                             @RequestParam(defaultValue = "0") int pagina,
                                             @RequestParam(defaultValue = "20") int tamanho) {
        return service.linhaDoTempo(criancaId, tipo, soComFotos, pagina, tamanho);
    }

    @Override
    @PostMapping("/registros")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistroResponse criar(@PathVariable UUID criancaId, @RequestBody RegistroInput dados) {
        return service.criar(criancaId, dados);
    }

    @Override
    @GetMapping("/registros/{id}")
    public RegistroResponse buscar(@PathVariable UUID criancaId, @PathVariable UUID id) {
        return service.buscar(criancaId, id);
    }

    @Override
    @PutMapping("/registros/{id}")
    public RegistroResponse atualizar(@PathVariable UUID criancaId, @PathVariable UUID id, @RequestBody RegistroInput dados) {
        return service.atualizar(criancaId, id, dados);
    }

    @Override
    @PostMapping("/retornos/{data}/realizado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marcarRetornoRealizado(@PathVariable UUID criancaId,
                                       @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        service.marcarRetornoRealizado(criancaId, data);
    }

    @Override
    @DeleteMapping("/registros/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID criancaId, @PathVariable UUID id) {
        service.excluir(criancaId, id);
    }
}

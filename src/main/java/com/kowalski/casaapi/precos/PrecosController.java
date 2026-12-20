package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.PainelPrecos;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/precos", produces = MediaType.APPLICATION_JSON_VALUE)
public class PrecosController implements PrecosControllerDoc {

    private final PrecosService service;

    @Override
    @GetMapping
    public PainelPrecos painel(@RequestParam(defaultValue = "30") int dias) {
        return service.painel(dias);
    }

    @Override
    @PostMapping(path = "/produtos", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoResponse criar(@RequestBody ProdutoInput dados) {
        return service.criar(dados);
    }

    @Override
    @PutMapping(path = "/produtos/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ProdutoResponse atualizar(@PathVariable long id, @RequestBody ProdutoInput dados) {
        return service.atualizar(id, dados);
    }

    @Override
    @DeleteMapping("/produtos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable long id) {
        service.remover(id);
    }
}

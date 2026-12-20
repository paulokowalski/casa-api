package com.kowalski.casaapi.pessoa;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/pessoas", produces = MediaType.APPLICATION_JSON_VALUE)
public class PessoaController implements PessoaControllerDoc {

    private final PessoaService pessoaService;

    @Override
    @GetMapping
    public List<PessoaResponse> listar() {
        return pessoaService.listar();
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PessoaResponse criar(@RequestBody PessoaInput input) {
        return pessoaService.criar(input);
    }

    @Override
    @PutMapping("/{id}")
    public PessoaResponse atualizar(@PathVariable Long id, @RequestBody PessoaInput input) {
        return pessoaService.atualizar(id, input);
    }

    @Override
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        pessoaService.excluir(id);
    }
}

package com.kowalski.casaapi.passagens;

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

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/passagens", produces = MediaType.APPLICATION_JSON_VALUE)
public class PassagensController implements PassagensControllerDoc {

    private final PassagensService service;
    private final RotasPassagemService rotas;
    private final ComprasDePassagemService compras;

    @Override
    @GetMapping
    public PassagensResponse listar(@RequestParam(defaultValue = "30") int dias) {
        return service.listar(dias);
    }

    @Override
    @PostMapping(path = "/rotas", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> criarRota(@RequestBody RotaPassagemInput input) {
        return rotas.criar(input);
    }

    @Override
    @PutMapping(path = "/rotas/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> atualizarRota(@PathVariable long id, @RequestBody RotaPassagemInput input) {
        return rotas.atualizar(id, input);
    }

    @Override
    @PutMapping(path = "/rotas/{id}/ativa", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> definirAtiva(@PathVariable long id, @RequestBody RotaAtivaInput input) {
        return rotas.definirAtiva(id, input.ativa());
    }

    @Override
    @DeleteMapping("/rotas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerRota(@PathVariable long id, @RequestParam(defaultValue = "false") boolean historico) {
        rotas.remover(id, historico);
    }

    @Override
    @GetMapping("/compras")
    public List<CompraDePassagem> listarCompras() {
        return compras.listar();
    }

    @Override
    @PostMapping(path = "/compras", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CompraGravada registrarCompra(@RequestBody NovaCompraInput input) {
        return compras.registrar(input);
    }

    @Override
    @PutMapping(path = "/compras/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CompraGravada atualizarCompra(@PathVariable long id, @RequestBody CompraInput input) {
        return compras.atualizar(id, input);
    }

    @Override
    @DeleteMapping("/compras/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desfazerCompra(@PathVariable long id, @RequestParam(defaultValue = "false") boolean tirarDaAgenda) {
        compras.desfazer(id, tirarDaAgenda);
    }
}

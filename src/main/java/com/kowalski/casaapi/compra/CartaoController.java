package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoResponse;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaDoCartao;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaEmAberto;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.comum.Competencias.de;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = CartaoController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
public class CartaoController implements CartaoControllerDoc {

    public static final String CAMINHO = "/v1/cartoes";

    private final CartaoService service;

    @Override
    @GetMapping
    public List<CartaoResponse> listar() {
        return service.listar();
    }

    @Override
    @GetMapping("/faturas-em-aberto")
    public List<FaturaEmAberto> faturasEmAberto() {
        return service.faturasEmAberto();
    }

    @Override
    @GetMapping("/{id}/faturas")
    public List<FaturaDoCartao> faturas(@PathVariable UUID id) {
        return service.faturas(id);
    }

    @Override
    @PutMapping("/{id}/faturas/{ano}/{mes}")
    public SituacaoDaFatura marcarFatura(@PathVariable UUID id,
                                         @PathVariable int ano,
                                         @PathVariable int mes,
                                         @RequestBody SituacaoDaFaturaInput dados) {
        return service.marcarFatura(id, de(ano, mes), dados);
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CartaoResponse criar(@RequestBody CartaoInput dados) {
        return service.criar(dados);
    }

    @Override
    @PutMapping("/{id}")
    public CartaoResponse atualizar(@PathVariable UUID id, @RequestBody CartaoInput dados) {
        return service.atualizar(id, dados);
    }

    @Override
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }
}

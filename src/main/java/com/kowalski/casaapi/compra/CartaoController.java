package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = CartaoController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Cartões", description = "Cadastro dos cartões de crédito (só administrador)")
public class CartaoController {

    public static final String CAMINHO = "/v1/cartoes";

    private final CartaoService service;

    @GetMapping
    @Operation(summary = "Cartões", description = "Em ordem de nome, com o dia de vencimento da fatura e quantas compras usam cada um.")
    public List<CartaoResponse> listar() {
        return service.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastrar cartão")
    public CartaoResponse criar(@RequestBody CartaoInput dados) {
        return service.criar(dados);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Alterar cartão", description = "O dia de vencimento é o que a agenda usa para a fatura.")
    public CartaoResponse atualizar(@PathVariable UUID id, @RequestBody CartaoInput dados) {
        return service.atualizar(id, dados);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir cartão", description = "Só cartão sem compras.")
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }
}

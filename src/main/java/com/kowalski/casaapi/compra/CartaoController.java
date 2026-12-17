package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoResponse;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaDoCartao;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Cartões", description = "Cadastro dos cartões de crédito (só administrador)")
public class CartaoController {

    public static final String CAMINHO = "/v1/cartoes";

    private final CartaoService service;

    @GetMapping
    @Operation(summary = "Cartões", description = "Em ordem de nome, com o dia de vencimento da fatura e quantas compras usam cada um.")
    public List<CartaoResponse> listar() {
        return service.listar();
    }

    @GetMapping("/{id}/faturas")
    @Operation(summary = "Faturas do cartão",
            description = "Parcelas de todas as compras do cartão, de todas as pessoas, agrupadas pelo mês em que vencem, "
                    + "do mês mais recente para o mais antigo, com o total de cada fatura e se ela está paga.")
    public List<FaturaDoCartao> faturas(@PathVariable UUID id) {
        return service.faturas(id);
    }

    @PutMapping("/{id}/faturas/{ano}/{mes}")
    @Operation(summary = "Marcar fatura do cartão como paga ou não paga",
            description = "Sem data do pagamento, vale a data de hoje.")
    public SituacaoDaFatura marcarFatura(@PathVariable UUID id,
                                         @Parameter(description = "Ano", example = "2026") @PathVariable int ano,
                                         @Parameter(description = "Mês (1 a 12)", example = "12") @PathVariable int mes,
                                         @Valid @RequestBody SituacaoDaFaturaInput dados) {
        return service.marcarFatura(id, de(ano, mes), dados);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastrar cartão")
    public CartaoResponse criar(@Valid @RequestBody CartaoInput dados) {
        return service.criar(dados);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Alterar cartão", description = "O dia de vencimento é o que a agenda usa para a fatura.")
    public CartaoResponse atualizar(@PathVariable UUID id, @Valid @RequestBody CartaoInput dados) {
        return service.atualizar(id, dados);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir cartão", description = "Só cartão sem compras.")
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }
}

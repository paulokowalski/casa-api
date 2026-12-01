package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.PainelPrecos;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@Tag(name = "Preços", description = "Produtos monitorados pelo robô de preços e o histórico. Só ADMIN.")
public class PrecosController {

    private final PrecosService service;

    @GetMapping
    @Operation(summary = "Produtos e histórico de preços",
            description = "Produtos (ativos e pausados) com o último e o menor preço, a média de 30 dias, os pontos do "
                    + "gráfico no período pedido (até 31 dias, um por busca; acima disso ou 0 = tudo, o menor de cada dia) "
                    + "e os alertas enviados.")
    @ApiResponse(responseCode = "200", description = "Produtos e histórico")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível")
    public PainelPrecos painel(@Parameter(description = "Dias de histórico no gráfico (0 = tudo)", example = "30")
                               @RequestParam(defaultValue = "30") int dias) {
        return service.painel(dias);
    }

    @PostMapping(path = "/produtos", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Novo produto", description = "O robô percebe em até 1 minuto e já faz a primeira busca.")
    @ApiResponse(responseCode = "201", description = "Produto criado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    public ProdutoResponse criar(@Valid @RequestBody ProdutoInput dados) {
        return service.criar(dados);
    }

    @PutMapping(path = "/produtos/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Editar ou pausar um produto", description = "Substitui o cadastro (use `ativo: false` para pausar).")
    @ApiResponse(responseCode = "200", description = "Produto atualizado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    public ProdutoResponse atualizar(@PathVariable long id, @Valid @RequestBody ProdutoInput dados) {
        return service.atualizar(id, dados);
    }

    @DeleteMapping("/produtos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir um produto", description = "O robô para de buscar e o histórico de preços e alertas é apagado.")
    @ApiResponse(responseCode = "204", description = "Produto excluído")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    public void remover(@PathVariable long id) {
        service.remover(id);
    }
}

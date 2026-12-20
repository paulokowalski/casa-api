package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.PainelPrecos;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Preços", description = "Produtos monitorados pelo robô de preços e o histórico. Só ADMIN.")
interface PrecosControllerDoc {

    @Operation(summary = "Produtos e histórico de preços",
            description = "Produtos (ativos e pausados) com o último e o menor preço, a média de 30 dias, os pontos do "
                    + "gráfico no período pedido (até 31 dias, um por busca; acima disso ou 0 = tudo, o menor de cada dia) "
                    + "e os alertas enviados.")
    @ApiResponse(responseCode = "200", description = "Produtos e histórico")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível")
    PainelPrecos painel(@Parameter(description = "Dias de histórico no gráfico (0 = tudo)", example = "30") int dias);

    @Operation(summary = "Novo produto", description = "O robô percebe em até 1 minuto e já faz a primeira busca.")
    @ApiResponse(responseCode = "201", description = "Produto criado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    ProdutoResponse criar(@Valid ProdutoInput dados);

    @Operation(summary = "Editar ou pausar um produto", description = "Substitui o cadastro (use `ativo: false` para pausar).")
    @ApiResponse(responseCode = "200", description = "Produto atualizado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    ProdutoResponse atualizar(long id, @Valid ProdutoInput dados);

    @Operation(summary = "Excluir um produto", description = "O robô para de buscar e o histórico de preços e alertas é apagado.")
    @ApiResponse(responseCode = "204", description = "Produto excluído")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    void remover(long id);
}

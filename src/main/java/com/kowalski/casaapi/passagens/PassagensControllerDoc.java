package com.kowalski.casaapi.passagens;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;

@Tag(name = "Passagens", description = "Rotas monitoradas pelo robô de passagens e o histórico de preços. Só ADMIN.")
interface PassagensControllerDoc {

    @Operation(summary = "Rotas e histórico de preços",
            description = "Rotas cadastradas (ativas e pausadas), uma série de preços por trecho e datas "
                    + "(viagens de hoje em diante), menor/maior/média e último preço de todo o histórico, e alertas enviados. "
                    + "Os pontos do gráfico são do período pedido: até 31 dias, um por busca; acima disso (ou 0 = tudo), "
                    + "o menor preço de cada dia. `desatualizado` = robô sem enviar há mais de duas rodadas.")
    @ApiResponse(responseCode = "200", description = "Rotas e histórico")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível ou robô ainda sem dados")
    PassagensResponse listar(@Parameter(description = "Dias de histórico no gráfico (0 = tudo)", example = "30") int dias);

    @Operation(summary = "Nova rota", description = "O robô percebe em até 30 s e já faz a primeira busca.")
    @ApiResponse(responseCode = "201", description = "Rota criada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    Map<String, Object> criarRota(@Valid RotaPassagemInput input);

    @Operation(summary = "Editar ou pausar uma rota",
            description = "Substitui a configuração (use `ativa: false` para pausar). Renomear leva junto o histórico.")
    @ApiResponse(responseCode = "200", description = "Rota atualizada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    @ApiResponse(responseCode = "404", description = "Rota não encontrada")
    Map<String, Object> atualizarRota(long id, @Valid RotaPassagemInput input);

    @Operation(summary = "Remover uma rota", description = "O robô para de buscar. Por padrão o histórico de preços fica guardado.")
    @ApiResponse(responseCode = "204", description = "Rota removida")
    @ApiResponse(responseCode = "404", description = "Rota não encontrada")
    void removerRota(long id,
                     @Parameter(description = "true = apaga também os preços e alertas desta rota") boolean historico);
}

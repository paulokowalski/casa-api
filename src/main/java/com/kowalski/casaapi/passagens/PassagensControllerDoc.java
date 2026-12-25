package com.kowalski.casaapi.passagens;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;

@Tag(name = "Passagens", description = "Rotas monitoradas pelo robô de passagens e o histórico de preços. Só ADMIN.")
interface PassagensControllerDoc {

    @Operation(summary = "Rotas e histórico de preços",
            description = "Rotas cadastradas (ativas, pausadas e com as datas vencidas), uma série de preços por trecho e "
                    + "datas da configuração atual de cada rota (viagens de amanhã em diante) e alertas enviados. "
                    + "`recente` = o último preço ainda vale como preço de agora: visto nas últimas 24 h ou no tempo de o "
                    + "robô fazer o dobro das buscas que a rota tem de combinações, o que for maior. `media` = últimos 30 dias do par origem e "
                    + "destino, nula com menos de `minimoDaMedia` buscas. "
                    + "Os pontos do gráfico são do período pedido: até 31 dias, um por busca; acima disso (ou 0 = tudo), "
                    + "o menor preço de cada dia. `desatualizado` = robô sem enviar há mais de duas rodadas. "
                    + "`semPrecoDesde` = o robô envia, mas não acha preço novo desde esse momento.")
    @ApiResponse(responseCode = "200", description = "Rotas e histórico")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível ou robô ainda sem dados")
    PassagensResponse listar(@Parameter(description = "Dias de histórico no gráfico (0 = tudo)", example = "30") int dias);

    @Operation(summary = "Nova rota", description = "O robô percebe em até 30 s e já faz a primeira busca.")
    @ApiResponse(responseCode = "201", description = "Rota criada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    Map<String, Object> criarRota(@Valid RotaPassagemInput input);

    @Operation(summary = "Editar uma rota",
            description = "Substitui a configuração. Renomear leva junto o histórico. Data que já estava na rota é aceita mesmo "
                    + "passada; data nova precisa ser depois de hoje. Mudar passageiros ou o máximo de escalas recomeça a conta: os "
                    + "preços anteriores ficam guardados, mas deixam de valer aqui (os alertas do robô no Telegram não mudam).")
    @ApiResponse(responseCode = "200", description = "Rota atualizada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou nome repetido")
    @ApiResponse(responseCode = "404", description = "Rota não encontrada")
    Map<String, Object> atualizarRota(long id, @Valid RotaPassagemInput input);

    @Operation(summary = "Pausar ou retomar uma rota",
            description = "Só muda se o robô busca ou não. Não retoma uma rota em que todas as datas já passaram.")
    @ApiResponse(responseCode = "200", description = "Rota atualizada")
    @ApiResponse(responseCode = "400", description = "Situação não informada ou todas as datas já passaram")
    @ApiResponse(responseCode = "404", description = "Rota não encontrada")
    Map<String, Object> definirAtiva(long id, @Valid RotaAtivaInput input);

    @Operation(summary = "Remover uma rota", description = "O robô para de buscar. Por padrão o histórico de preços fica guardado.")
    @ApiResponse(responseCode = "204", description = "Rota removida")
    @ApiResponse(responseCode = "404", description = "Rota não encontrada")
    void removerRota(long id,
                     @Parameter(description = "true = apaga também os preços e alertas desta rota") boolean historico);

    @Operation(summary = "Passagens compradas",
            description = "Da compra mais nova para a mais antiga. `mediaDaEpoca` = média de 30 dias do trecho no dia da compra.")
    @ApiResponse(responseCode = "200", description = "Compras")
    @ApiResponse(responseCode = "503", description = "Postgres indisponível")
    List<CompraDePassagem> listarCompras();

    @Operation(summary = "Comprei",
            description = "Grava a compra e pausa a rota. Com `naAgenda`, cria um compromisso da ida até a volta na Agenda de quem "
                    + "está registrando; se só a Agenda falhar, a compra fica gravada e a resposta traz `falhouNaAgenda`.")
    @ApiResponse(responseCode = "201", description = "Compra gravada e rota pausada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Rota não encontrada")
    CompraGravada registrarCompra(@Valid NovaCompraInput input);

    @Operation(summary = "Editar uma compra",
            description = "Mudar as datas ou o trecho muda também o compromisso na Agenda de quem comprou, se ele existir. Mudar o "
                    + "trecho refaz a média da época.")
    @ApiResponse(responseCode = "200", description = "Compra atualizada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Compra não encontrada")
    CompraGravada atualizarCompra(long id, @Valid CompraInput input);

    @Operation(summary = "Desfazer uma compra", description = "Não retoma a rota.")
    @ApiResponse(responseCode = "204", description = "Compra desfeita")
    @ApiResponse(responseCode = "404", description = "Compra não encontrada")
    void desfazerCompra(long id,
                        @Parameter(description = "true = apaga também o compromisso, se for de quem está desfazendo")
                        boolean tirarDaAgenda);
}

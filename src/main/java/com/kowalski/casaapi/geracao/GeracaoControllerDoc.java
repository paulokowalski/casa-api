package com.kowalski.casaapi.geracao;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Tag(name = "Geração solar", description = "Potência e energia gerada pelo inversor solar, lidas do histórico do Home Assistant e dos relatórios anuais importados. Só ADMIN.")
interface GeracaoControllerDoc {

    @Operation(summary = "Geração de um dia", description = "Leituras de potência ao longo do dia e a energia total gerada (kWh).")
    @ApiResponse(responseCode = "200", description = "Leituras do dia")
    @ApiResponse(responseCode = "404", description = "Sem dados de geração")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    GeracaoDiariaResponse doDia(@Parameter(description = "Dia (aaaa-mm-dd)", example = "2026-11-15") LocalDate data);

    @Operation(summary = "Saúde do sistema solar", description = "Confere se o inversor manda dados, se ontem houve geração, se os últimos dias renderam o normal para a época e se os dois medidores concordam.")
    @ApiResponse(responseCode = "200", description = "Situação e alertas")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    SaudeDoSolar.SaudeSolar saude();

    @Operation(summary = "Geração por dia no mês", description = "Energia gerada (kWh) em cada dia do mês.")
    @ApiResponse(responseCode = "200", description = "Geração por dia")
    @ApiResponse(responseCode = "404", description = "Sem dados de geração")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    GeracaoMensalResponse doMes(@Parameter(description = "Ano", example = "2026") int ano,
                                @Parameter(description = "Mês (1 a 12)", example = "11") int mes);

    @Operation(summary = "Geração por mês no ano", description = "Energia gerada (kWh) em cada mês do ano.")
    @ApiResponse(responseCode = "200", description = "Geração por mês")
    @ApiResponse(responseCode = "404", description = "Sem dados de geração")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    List<GeracaoMesAnoResponse> doAno(@Parameter(description = "Ano", example = "2026") int ano);

    @Operation(summary = "Importar relatório anual do inversor", description = "Produção de cada mês do ano, em kWh, "
            + "copiada do relatório anual do inversor (linha 'Monthly Production(kWh)'): o campo 'ano' e um campo por mês, "
            + "de \"1\" a \"12\" (texto ou número; aceita '1234.50' e '1.234,50'). Meses ausentes, vazios ou zerados ficam "
            + "de fora e importar o mesmo ano de novo substitui os valores. Devolve os meses gravados. Só ADMIN.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
            {"ano": "2024", "1": "382.60", "2": "373.90", "3": "406.20", "4": "366.20", "5": "427.00", "6": "402.90",
             "7": "458.70", "8": "534.20", "9": "542.60", "10": "538.40", "11": "504.10", "12": "461.20"}""")))
    @ApiResponse(responseCode = "200", description = "Meses gravados")
    @ApiResponse(responseCode = "400", description = "Ano ou produção inválidos, ou mês que ainda não chegou")
    List<GeracaoMesAnoResponse> importarRelatorioAnual(Map<String, String> relatorio);
}

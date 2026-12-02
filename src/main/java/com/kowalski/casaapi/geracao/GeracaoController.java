package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = GeracaoController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Geração solar", description = "Potência e energia gerada pelo inversor solar, lidas do histórico do Home Assistant e dos relatórios anuais importados. Só ADMIN.")
public class GeracaoController {

    public static final String CAMINHO = "/v1/geracao-solar";
    public static final String CAMINHO_RELATORIO_ANUAL = CAMINHO + "/relatorio-anual";

    private final GeracaoService geracaoService;

    private static <T> T encontrado(T valor) {
        if (valor == null) throw new RecursoNaoEncontradoException("Sem dados de geração");
        return valor;
    }

    @GetMapping
    @Operation(summary = "Geração de um dia", description = "Leituras de potência ao longo do dia e a energia total gerada (kWh).")
    @ApiResponse(responseCode = "200", description = "Leituras do dia")
    @ApiResponse(responseCode = "404", description = "Sem dados de geração")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    public GeracaoDiariaResponse doDia(@Parameter(description = "Dia (aaaa-mm-dd)", example = "2026-11-15")
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return encontrado(geracaoService.doDia(data));
    }

    @GetMapping("/{ano}/{mes}")
    @Operation(summary = "Geração por dia no mês", description = "Energia gerada (kWh) em cada dia do mês.")
    @ApiResponse(responseCode = "200", description = "Geração por dia")
    @ApiResponse(responseCode = "404", description = "Sem dados de geração")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    public GeracaoMensalResponse doMes(@Parameter(description = "Ano", example = "2026") @PathVariable int ano,
                                       @Parameter(description = "Mês (1 a 12)", example = "11") @PathVariable int mes) {
        return encontrado(geracaoService.doMes(ano, mes));
    }

    @GetMapping("/{ano}")
    @Operation(summary = "Geração por mês no ano", description = "Energia gerada (kWh) em cada mês do ano.")
    @ApiResponse(responseCode = "200", description = "Geração por mês")
    @ApiResponse(responseCode = "404", description = "Sem dados de geração")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    public List<GeracaoMesAnoResponse> doAno(@Parameter(description = "Ano", example = "2026") @PathVariable int ano) {
        return encontrado(geracaoService.doAno(ano));
    }

    @PostMapping(path = "/relatorio-anual", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Importar relatório anual do inversor", description = "Produção de cada mês do ano, em kWh, "
            + "copiada do relatório anual do inversor (linha 'Monthly Production(kWh)'): o campo 'ano' e um campo por mês, "
            + "de \"1\" a \"12\" (texto ou número; aceita '1234.50' e '1.234,50'). Meses ausentes, vazios ou zerados ficam "
            + "de fora e importar o mesmo ano de novo substitui os valores. Devolve os meses gravados. Só ADMIN.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
            {"ano": "2024", "1": "382.60", "2": "373.90", "3": "406.20", "4": "366.20", "5": "427.00", "6": "402.90",
             "7": "458.70", "8": "534.20", "9": "542.60", "10": "538.40", "11": "504.10", "12": "461.20"}""")))
    @ApiResponse(responseCode = "200", description = "Meses gravados")
    @ApiResponse(responseCode = "400", description = "Ano ou produção inválidos, ou mês que ainda não chegou")
    public List<GeracaoMesAnoResponse> importarRelatorioAnual(@RequestBody Map<String, String> relatorio) {
        return geracaoService.importarRelatorioAnual(RelatorioAnual.de(relatorio));
    }
}

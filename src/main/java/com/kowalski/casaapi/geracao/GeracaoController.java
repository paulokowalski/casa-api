package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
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
public class GeracaoController implements GeracaoControllerDoc {

    public static final String CAMINHO = "/v1/geracao-solar";
    public static final String CAMINHO_RELATORIO_ANUAL = CAMINHO + "/relatorio-anual";

    private final GeracaoService geracaoService;

    private static <T> T encontrado(T valor) {
        if (valor == null) throw new RecursoNaoEncontradoException("Sem dados de geração");
        return valor;
    }

    @Override
    @GetMapping
    public GeracaoDiariaResponse doDia(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return encontrado(geracaoService.doDia(data));
    }

    @Override
    @GetMapping("/saude")
    public SaudeDoSolar.SaudeSolar saude() {
        return geracaoService.saude();
    }

    @Override
    @GetMapping("/{ano}/{mes}")
    public GeracaoMensalResponse doMes(@PathVariable int ano, @PathVariable int mes) {
        return encontrado(geracaoService.doMes(ano, mes));
    }

    @Override
    @GetMapping("/{ano}")
    public List<GeracaoMesAnoResponse> doAno(@PathVariable int ano) {
        return encontrado(geracaoService.doAno(ano));
    }

    @Override
    @PostMapping(path = "/relatorio-anual", consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<GeracaoMesAnoResponse> importarRelatorioAnual(@RequestBody Map<String, String> relatorio) {
        return geracaoService.importarRelatorioAnual(RelatorioAnual.de(relatorio));
    }
}

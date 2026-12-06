package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.TarifaEnergiaService.TarifaEnergia;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = TarifaEnergiaController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Geração solar")
public class TarifaEnergiaController {

    public static final String CAMINHO = GeracaoController.CAMINHO + "/tarifa";

    private final TarifaEnergiaService tarifas;

    @GetMapping
    @Operation(summary = "Tarifa de energia do usuário", description = "A mesma em todos os aparelhos. Só ADMIN.")
    @ApiResponse(responseCode = "200", description = "Tarifa (vazia se ainda não informada)")
    public TarifaEnergia obter() {
        return tarifas.doUsuario();
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Gravar a tarifa de energia", description = "Vazio ou zero apaga; o valor é arredondado para 4 casas e precisa ser maior que 0 e menor que 100. Só ADMIN.")
    @ApiResponse(responseCode = "200", description = "Tarifa gravada")
    @ApiResponse(responseCode = "400", description = "Valor negativo ou fora do esperado para R$ por kWh")
    public TarifaEnergia salvar(@RequestBody TarifaEnergia dados) {
        return tarifas.salvar(dados);
    }
}

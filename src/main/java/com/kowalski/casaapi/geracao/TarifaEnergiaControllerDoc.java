package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.TarifaEnergiaService.TarifaEnergia;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Geração solar")
interface TarifaEnergiaControllerDoc {

    @Operation(summary = "Tarifa de energia do usuário", description = "A mesma em todos os aparelhos. Só ADMIN.")
    @ApiResponse(responseCode = "200", description = "Tarifa (vazia se ainda não informada)")
    TarifaEnergia obter();

    @Operation(summary = "Gravar a tarifa de energia", description = "Vazio ou zero apaga; o valor é arredondado para 4 casas e precisa ser maior que 0 e menor que 100. Só ADMIN.")
    @ApiResponse(responseCode = "200", description = "Tarifa gravada")
    @ApiResponse(responseCode = "400", description = "Valor negativo ou fora do esperado para R$ por kWh")
    TarifaEnergia salvar(TarifaEnergia dados);
}

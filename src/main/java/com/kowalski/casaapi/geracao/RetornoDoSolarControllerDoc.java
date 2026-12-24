package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Tag(name = "Geração solar")
interface RetornoDoSolarControllerDoc {

    String MES_INVALIDO = "O mês vai de 1 a 12";

    @Operation(summary = "Custo e data da instalação do sistema solar", description = "Um cadastro só para a casa. Só ADMIN.")
    @ApiResponse(responseCode = "200", description = "Custo e data (vazios se ainda não informados)")
    Sistema sistema();

    @Operation(summary = "Gravar o custo e a data da instalação", description = "Vazio apaga; o custo é arredondado para 2 casas e precisa ser maior que zero; a data precisa ser a partir de 2000 e não pode ser no futuro. Só ADMIN.")
    @ApiResponse(responseCode = "200", description = "Cadastro gravado")
    @ApiResponse(responseCode = "400", description = "Custo zero ou negativo, ou data antes de 2000 ou no futuro")
    Sistema salvarSistema(Sistema dados);

    @Operation(summary = "Economia e retorno do sistema solar", description = "Economia do mês, do ano e desde a instalação "
            + "pela tarifa do usuário, a geração do mesmo mês no ano anterior e quanto do custo já voltou, com os meses que "
            + "faltam pela média dos últimos 12 meses completos (o mês da instalação só entra se ela foi no dia 1). Sem tarifa, a economia vem vazia; sem custo, o retorno. Só ADMIN.")
    @ApiResponse(responseCode = "200", description = "Economia e retorno")
    @ApiResponse(responseCode = "400", description = "Mês fora de 1 a 12")
    @ApiResponse(responseCode = "503", description = "Histórico do Home Assistant indisponível")
    RetornoDoSolar.RetornoSolar retorno(@Parameter(description = "Ano", example = "2026") int ano,
                                        @Parameter(description = "Mês (1 a 12)", example = "12")
                                        @Min(value = 1, message = MES_INVALIDO) @Max(value = 12, message = MES_INVALIDO) int mes);
}

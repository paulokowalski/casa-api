package com.kowalski.casaapi.filtro;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Filtros", description = "Opções para os filtros e formulários das telas (pares código/descrição)")
interface FiltroControllerDoc {

    @Operation(summary = "Anos com parcelas", description = "Do mais recente para o mais antigo. O usuário comum vê só os anos com parcelas dele.")
    List<FiltroResponse> anos();

    @Operation(summary = "Meses do ano com parcelas", description = "Código com dois dígitos (\"01\") e nome do mês. O usuário comum vê só os meses com parcelas dele.")
    List<FiltroResponse> meses(@Parameter(description = "Ano", example = "2026") String ano);

    @Operation(summary = "Pessoas com parcelas no mês", description = "O usuário comum recebe só a si mesmo.")
    List<FiltroResponse> pessoas(@Parameter(description = "Ano", example = "2026") String ano,
                                 @Parameter(description = "Mês (1 a 12)", example = "11") String mes);

    @Operation(summary = "Cartões usados pela pessoa no mês")
    List<FiltroResponse> cartoes(@Parameter(description = "Ano", example = "2026") String ano,
                                 @Parameter(description = "Mês (1 a 12)", example = "11") String mes,
                                 @Parameter(description = "Nome da pessoa", example = "PAULO") String pessoa);

    @Operation(summary = "Categorias", description = "Código = id (UUID) da categoria.")
    List<FiltroResponse> categorias();

    @Operation(summary = "Tipos de lançamento (cartões)",
            description = "Código = id (UUID), usado em `tipoLancamentoId` ao cadastrar compras. Traz os dias de fechamento e de vencimento, que definem a fatura da compra.")
    List<TipoDeLancamentoResponse> tiposLancamento();
}

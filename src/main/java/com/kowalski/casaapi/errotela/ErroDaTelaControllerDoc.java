package com.kowalski.casaapi.errotela;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Erros da tela", description = "Erros que derrubaram uma tela do front, gravados no log da API (erros-tela.log)")
interface ErroDaTelaControllerDoc {

    @Operation(summary = "Registrar erro da tela",
            description = "Grava no log o erro que derrubou uma tela: mensagem, pilhas, endereço da tela (sem parâmetros), "
                    + "versão do front, navegador e a pessoa logada. Textos longos são cortados. Nada vai para o banco.")
    @ApiResponse(responseCode = "204", description = "Registrado")
    void registrar(ErroDaTelaInput erro);
}

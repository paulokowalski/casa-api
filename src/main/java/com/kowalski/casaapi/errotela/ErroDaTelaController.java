package com.kowalski.casaapi.errotela;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = ErroDaTelaController.CAMINHO)
@Tag(name = "Erros da tela", description = "Erros que derrubaram uma tela do front, gravados no log da API (erros-tela.log)")
public class ErroDaTelaController {

    public static final String CAMINHO = "/v1/erros-tela";

    private final ErroDaTelaService erroDaTelaService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Registrar erro da tela",
            description = "Grava no log o erro que derrubou uma tela: mensagem, pilhas, endereço da tela (sem parâmetros), "
                    + "versão do front, navegador e a pessoa logada. Textos longos são cortados. Nada vai para o banco.")
    @ApiResponse(responseCode = "204", description = "Registrado")
    public void registrar(@RequestBody ErroDaTelaInput erro) {
        erroDaTelaService.registrar(erro);
    }
}

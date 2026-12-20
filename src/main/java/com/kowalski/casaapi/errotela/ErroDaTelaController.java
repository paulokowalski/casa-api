package com.kowalski.casaapi.errotela;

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
public class ErroDaTelaController implements ErroDaTelaControllerDoc {

    public static final String CAMINHO = "/v1/erros-tela";

    private final ErroDaTelaService erroDaTelaService;

    @Override
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrar(@RequestBody ErroDaTelaInput erro) {
        erroDaTelaService.registrar(erro);
    }
}

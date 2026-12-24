package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.RetornoDoSolarService.Sistema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = GeracaoController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
public class RetornoDoSolarController implements RetornoDoSolarControllerDoc {

    private final RetornoDoSolarService retornos;

    @Override
    @GetMapping("/sistema")
    public Sistema sistema() {
        return retornos.sistema();
    }

    @Override
    @PutMapping(path = "/sistema", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Sistema salvarSistema(@RequestBody(required = false) Sistema dados) {
        return retornos.salvar(dados);
    }

    @Override
    @GetMapping("/retorno")
    public RetornoDoSolar.RetornoSolar retorno(@RequestParam int ano, @RequestParam int mes) {
        return retornos.retorno(ano, mes);
    }
}

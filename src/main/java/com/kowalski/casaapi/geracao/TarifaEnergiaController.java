package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.geracao.TarifaEnergiaService.TarifaEnergia;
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
public class TarifaEnergiaController implements TarifaEnergiaControllerDoc {

    public static final String CAMINHO = GeracaoController.CAMINHO + "/tarifa";

    private final TarifaEnergiaService tarifas;

    @Override
    @GetMapping
    public TarifaEnergia obter() {
        return tarifas.doUsuario();
    }

    @Override
    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public TarifaEnergia salvar(@RequestBody TarifaEnergia dados) {
        return tarifas.salvar(dados);
    }
}

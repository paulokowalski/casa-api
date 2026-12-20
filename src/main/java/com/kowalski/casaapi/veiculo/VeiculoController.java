package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.OpcaoFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoInput;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/veiculos", produces = MediaType.APPLICATION_JSON_VALUE)
public class VeiculoController implements VeiculoControllerDoc {

    private final VeiculoService service;

    @Override
    @GetMapping
    public List<VeiculoResponse> listar() {
        return service.listar();
    }

    @Override
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public VeiculoResponse criar(@RequestBody VeiculoInput dados) {
        return service.criar(dados);
    }

    @Override
    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public VeiculoResponse atualizar(@PathVariable UUID id, @RequestBody VeiculoInput dados) {
        return service.atualizar(id, dados);
    }

    @Override
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable UUID id) {
        service.remover(id);
    }

    @Override
    @GetMapping("/fipe/marcas")
    public List<OpcaoFipe> marcas() {
        return service.marcas();
    }

    @Override
    @GetMapping("/fipe/marcas/{marca}/modelos")
    public List<OpcaoFipe> modelos(@PathVariable String marca) {
        return service.modelos(marca);
    }

    @Override
    @GetMapping("/fipe/marcas/{marca}/modelos/{modelo}/anos")
    public List<OpcaoFipe> anos(@PathVariable String marca, @PathVariable String modelo) {
        return service.anos(marca, modelo);
    }

    @Override
    @GetMapping("/fipe/marcas/{marca}/modelos/{modelo}/anos/{ano}")
    public ConsultaFipe consultarModelo(@PathVariable String marca, @PathVariable String modelo, @PathVariable String ano) {
        return service.consultarModelo(marca, modelo, ano);
    }

    @Override
    @GetMapping("/fipe/codigos/{codigo}/anos")
    public List<OpcaoFipe> anosDoCodigo(@PathVariable String codigo) {
        return service.anosDoCodigo(codigo);
    }

    @Override
    @GetMapping("/fipe/codigos/{codigo}/anos/{ano}")
    public ConsultaFipe consultar(@PathVariable String codigo, @PathVariable String ano) {
        return service.consultar(codigo, ano);
    }
}

package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.CuidadoDtos.ConclusaoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemInput;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequestMapping(path = "/v1/veiculos/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class CuidadoController implements CuidadoControllerDoc {

    private final CuidadoService service;

    @Override
    @PostMapping(path = "/cuidados", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void adicionar(@PathVariable UUID id, @RequestBody CuidadoInput dados) {
        service.adicionar(id, dados);
    }

    @Override
    @PutMapping(path = "/cuidados/{cuidadoId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void alterar(@PathVariable UUID id, @PathVariable UUID cuidadoId, @RequestBody CuidadoInput dados) {
        service.alterar(id, cuidadoId, dados);
    }

    @Override
    @PostMapping(path = "/cuidados/{cuidadoId}/feito", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void concluir(@PathVariable UUID id, @PathVariable UUID cuidadoId, @RequestBody ConclusaoInput conclusao) {
        service.concluir(id, cuidadoId, conclusao);
    }

    @Override
    @PostMapping(path = "/cuidados/{cuidadoId}/feitos", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void adicionarFeito(@PathVariable UUID id, @PathVariable UUID cuidadoId, @RequestBody FeitoInput dados) {
        service.adicionarFeito(id, cuidadoId, dados);
    }

    @Override
    @PutMapping(path = "/cuidados/{cuidadoId}/feitos/{feitoId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void alterarFeito(@PathVariable UUID id, @PathVariable UUID cuidadoId, @PathVariable UUID feitoId,
                             @RequestBody FeitoInput dados) {
        service.alterarFeito(id, cuidadoId, feitoId, dados);
    }

    @Override
    @DeleteMapping("/cuidados/{cuidadoId}/feitos/{feitoId}")
    public void removerFeito(@PathVariable UUID id, @PathVariable UUID cuidadoId, @PathVariable UUID feitoId) {
        service.removerFeito(id, cuidadoId, feitoId);
    }

    @Override
    @DeleteMapping("/cuidados/{cuidadoId}")
    public void remover(@PathVariable UUID id, @PathVariable UUID cuidadoId) {
        service.remover(id, cuidadoId);
    }

    @Override
    @PostMapping(path = "/quilometragens", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void registrarQuilometragem(@PathVariable UUID id, @RequestBody QuilometragemInput dados) {
        service.registrarQuilometragem(id, dados.km());
    }

    @Override
    @DeleteMapping("/quilometragens/{registroId}")
    public void apagarQuilometragem(@PathVariable UUID id, @PathVariable UUID registroId) {
        service.apagarQuilometragem(id, registroId);
    }
}

package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.crescimento.medida.MedidaDtos.*;
import com.kowalski.casaapi.crescimento.oms.Indicador;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MedicaoController implements MedicaoControllerDoc {

    private final MedicaoService service;

    @Override
    @GetMapping("/medicoes")
    public List<MedicaoResponse> listar(@PathVariable UUID criancaId) {
        return service.listar(criancaId);
    }

    @Override
    @PostMapping("/medicoes")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicaoResponse criar(@PathVariable UUID criancaId, @RequestBody MedicaoInput dados) {
        return service.criar(criancaId, dados);
    }

    @Override
    @PutMapping("/medicoes/{id}")
    public MedicaoResponse atualizar(@PathVariable UUID criancaId, @PathVariable UUID id, @RequestBody MedicaoInput dados) {
        return service.atualizar(criancaId, id, dados);
    }

    @Override
    @DeleteMapping("/medicoes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID criancaId, @PathVariable UUID id) {
        service.excluir(criancaId, id);
    }

    @Override
    @GetMapping("/resumo")
    public ResumoResponse resumo(@PathVariable UUID criancaId) {
        return service.resumo(criancaId);
    }

    @Override
    @GetMapping("/curvas/{indicador}")
    public CurvaResponse curva(@PathVariable UUID criancaId, @PathVariable Indicador indicador) {
        return service.curva(criancaId, indicador);
    }
}

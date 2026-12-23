package com.kowalski.casaapi.crescimento.consulta;

import com.kowalski.casaapi.crescimento.consulta.ConsultaDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}", produces = MediaType.APPLICATION_JSON_VALUE)
public class ConsultaController implements ConsultaControllerDoc {

    private final ConsultaService consultas;
    private final PerguntaService perguntas;

    @Override
    @GetMapping("/consultas")
    public List<ConsultaResponse> abertas(@PathVariable UUID criancaId) {
        return consultas.abertas(criancaId);
    }

    @Override
    @PostMapping("/consultas")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsultaResponse marcar(@PathVariable UUID criancaId, @RequestBody ConsultaInput dados) {
        return consultas.marcar(criancaId, dados);
    }

    @Override
    @PutMapping("/consultas/{id}")
    public ConsultaResponse remarcar(@PathVariable UUID criancaId, @PathVariable UUID id, @RequestBody ConsultaInput dados) {
        return consultas.remarcar(criancaId, id, dados);
    }

    @Override
    @DeleteMapping("/consultas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desmarcar(@PathVariable UUID criancaId, @PathVariable UUID id) {
        consultas.desmarcar(criancaId, id);
    }

    @Override
    @GetMapping("/perguntas")
    public List<PerguntaResponse> perguntas(@PathVariable UUID criancaId) {
        return perguntas.listar(criancaId);
    }

    @Override
    @PostMapping("/perguntas")
    @ResponseStatus(HttpStatus.CREATED)
    public PerguntaResponse perguntar(@PathVariable UUID criancaId, @RequestBody PerguntaInput dados) {
        return perguntas.criar(criancaId, dados);
    }

    @Override
    @PutMapping("/perguntas/{id}")
    public PerguntaResponse alterarPergunta(@PathVariable UUID criancaId, @PathVariable UUID id, @RequestBody PerguntaInput dados) {
        return perguntas.alterar(criancaId, id, dados);
    }

    @Override
    @DeleteMapping("/perguntas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirPergunta(@PathVariable UUID criancaId, @PathVariable UUID id) {
        perguntas.excluir(criancaId, id);
    }
}

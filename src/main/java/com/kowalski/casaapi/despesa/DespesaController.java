package com.kowalski.casaapi.despesa;

import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/despesas", produces = MediaType.APPLICATION_JSON_VALUE)
public class DespesaController implements DespesaControllerDoc {

    private final DespesaService despesaService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping("/{ano}")
    public DespesaAnualResponse doAno(@PathVariable String ano, @RequestParam String pessoa) {
        DespesaAnualResponse r = despesaService.buscarDespesasAnuais(ano, usuarioLogado.nomePessoa(pessoa));
        if (r == null || r.despesasPorMes().isEmpty()) throw new RecursoNaoEncontradoException("Nenhuma despesa no ano");
        return r;
    }
}

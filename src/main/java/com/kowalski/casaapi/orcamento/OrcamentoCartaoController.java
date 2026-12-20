package com.kowalski.casaapi.orcamento;

import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import static com.kowalski.casaapi.comum.Competencias.de;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/orcamentos-cartao", produces = MediaType.APPLICATION_JSON_VALUE)
public class OrcamentoCartaoController implements OrcamentoCartaoControllerDoc {

    private final OrcamentoCartaoService orcamentoService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping("/{ano}/{mes}")
    public OrcamentoCartaoResponse obter(@PathVariable int ano, @PathVariable int mes, @RequestParam Long pessoaId) {
        return orcamentoService.obter(usuarioLogado.pessoaId(pessoaId), de(ano, mes));
    }

    @Override
    @PutMapping("/{ano}/{mes}")
    public OrcamentoCartaoResponse salvar(@PathVariable int ano,
                                          @PathVariable int mes,
                                          @RequestParam Long pessoaId,
                                          @RequestBody OrcamentoCartaoInput input) {
        return orcamentoService.salvar(usuarioLogado.pessoaId(pessoaId), de(ano, mes), input);
    }
}

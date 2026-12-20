package com.kowalski.casaapi.renda;

import com.kowalski.casaapi.pessoa.UsuarioLogado;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import static com.kowalski.casaapi.comum.Competencias.de;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/rendas", produces = MediaType.APPLICATION_JSON_VALUE)
public class RendaController implements RendaControllerDoc {

    private final RendaService rendaService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping("/{ano}/{mes}")
    public RendaResponse obter(@PathVariable int ano, @PathVariable int mes, @RequestParam Long pessoaId) {
        return rendaService.obter(usuarioLogado.pessoaId(pessoaId), de(ano, mes));
    }

    @Override
    @PutMapping("/{ano}/{mes}")
    public RendaResponse salvar(@PathVariable int ano,
                                @PathVariable int mes,
                                @RequestParam Long pessoaId,
                                @RequestBody RendaInput input) {
        return rendaService.salvar(usuarioLogado.pessoaId(pessoaId), de(ano, mes), input);
    }
}

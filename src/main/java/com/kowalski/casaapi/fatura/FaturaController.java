package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.pessoa.UsuarioLogado;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import static com.kowalski.casaapi.comum.Competencias.de;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/faturas", produces = MediaType.APPLICATION_JSON_VALUE)
public class FaturaController implements FaturaControllerDoc {

    private final FaturaService faturaService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping("/{ano}/{mes}")
    public FaturaResponse obter(@PathVariable int ano, @PathVariable int mes, @RequestParam Long pessoaId) {
        return faturaService.obter(usuarioLogado.pessoaId(pessoaId), de(ano, mes));
    }

    @Override
    @PutMapping("/{ano}/{mes}")
    public FaturaResponse salvar(@PathVariable int ano,
                                 @PathVariable int mes,
                                 @RequestParam Long pessoaId,
                                 @RequestBody FaturaInput input) {
        return faturaService.salvar(usuarioLogado.pessoaId(pessoaId), de(ano, mes), input);
    }
}

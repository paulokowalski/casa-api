package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.comum.Competencias.de;
import static com.kowalski.casaapi.comum.Competencias.parse;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/faturas", produces = MediaType.APPLICATION_JSON_VALUE)
public class FaturaController implements FaturaControllerDoc {

    private final FaturaService faturaService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping
    public List<FaturaResponse> listar(@RequestParam Long pessoaId, @RequestParam String de, @RequestParam String ate) {
        return faturaService.doPeriodo(usuarioLogado.pessoaId(pessoaId), parse(de, "de"), parse(ate, "ate"));
    }

    @Override
    @PutMapping("/{ano}/{mes}/cartoes/{cartaoId}")
    public SituacaoDaFatura marcar(@PathVariable int ano,
                                   @PathVariable int mes,
                                   @PathVariable UUID cartaoId,
                                   @RequestBody SituacaoDaFaturaInput dados) {
        return faturaService.marcar(cartaoId, de(ano, mes), dados);
    }
}

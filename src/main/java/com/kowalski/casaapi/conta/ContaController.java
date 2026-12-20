package com.kowalski.casaapi.conta;

import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.comum.Competencias.parse;
import static com.kowalski.casaapi.comum.Competencias.parseOuNulo;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/contas", produces = MediaType.APPLICATION_JSON_VALUE)
public class ContaController implements ContaControllerDoc {

    private final ContaService contaService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping
    public List<ContaResponse> listar(@RequestParam Long pessoaId) {
        return contaService.listar(usuarioLogado.pessoaId(pessoaId));
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContaResponse criar(@RequestBody ContaInput input) {
        return contaService.criar(input);
    }

    @Override
    @PutMapping("/{id}")
    public ContaResponse editar(@PathVariable UUID id,
                                @RequestBody ContaInput input,
                                @RequestParam(required = false) String aPartirDe) {
        return contaService.editar(id, input, parseOuNulo(aPartirDe, "aPartirDe"));
    }

    @Override
    @PostMapping("/{id}/antecipacao")
    public ContaResponse antecipar(@PathVariable UUID id, @RequestBody AntecipacaoInput input) {
        return contaService.antecipar(id, input);
    }

    @Override
    @GetMapping("/{id}/extrato")
    public ExtratoDoFinanciamento extrato(@PathVariable UUID id) {
        return contaService.extrato(id);
    }

    @Override
    @DeleteMapping("/{id}/antecipacao")
    public ContaResponse desfazerAntecipacao(@PathVariable UUID id) {
        return contaService.desfazerAntecipacao(id);
    }

    @Override
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id, @RequestParam(required = false) String aPartirDe) {
        contaService.excluir(id, parseOuNulo(aPartirDe, "aPartirDe"));
    }

    @Override
    @GetMapping("/lancamentos")
    public List<LancamentoResponse> lancamentos(
            @RequestParam Long pessoaId,
            @RequestParam String de,
            @RequestParam String ate) {
        return contaService.lancamentos(usuarioLogado.pessoaId(pessoaId), parse(de, "de"), parse(ate, "ate"));
    }

    @Override
    @PatchMapping("/lancamentos/{id}")
    public LancamentoResponse atualizarLancamento(@PathVariable UUID id, @RequestBody LancamentoInput input) {
        return contaService.atualizarLancamento(id, input);
    }
}

package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.MensagemResponse;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/compras", produces = MediaType.APPLICATION_JSON_VALUE)
public class CompraController implements CompraControllerDoc {

    private static final String TODOS = "TODOS";

    private final CompraService compraService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping
    public List<CompraRegistroResponse> listar(
            @RequestParam(required = false) String pessoa,
            @RequestParam(required = false) String cartao) {
        return compraService.buscarTodos(StringUtils.hasText(pessoa) ? usuarioLogado.nomePessoa(pessoa) : null, cartao);
    }

    @Override
    @GetMapping("/parcelas")
    public CompraResponse parcelasDoPeriodo(
            @RequestParam String de,
            @RequestParam String ate,
            @RequestParam String pessoa,
            @RequestParam(defaultValue = TODOS) String cartao) {
        return compraService.buscarPorPeriodo(de, ate, usuarioLogado.nomePessoa(pessoa), cartao);
    }

    @Override
    @GetMapping("/parcelas/{ano}/{mes}")
    public CompraResponse parcelasDoMes(
            @PathVariable String ano,
            @PathVariable String mes,
            @RequestParam String pessoa,
            @RequestParam(defaultValue = TODOS) String cartao,
            @RequestParam(defaultValue = TODOS) String ultimaParcela) {
        return compraService.buscarPorMesENome(ano, mes, usuarioLogado.nomePessoa(pessoa), cartao, ultimaParcela);
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MensagemResponse criar(@RequestBody CompraInput input) {
        compraService.salvar(input);
        return new MensagemResponse("Cadastro realizado com sucesso.");
    }

    @Override
    @PutMapping("/{id}")
    public MensagemResponse editar(@PathVariable UUID id, @RequestBody CompraInput input) {
        compraService.editar(id, input);
        return new MensagemResponse("Compra editada com sucesso.");
    }

    @Override
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        compraService.remover(id);
    }
}

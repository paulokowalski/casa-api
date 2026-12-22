package com.kowalski.casaapi.filtro;

import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/filtros", produces = MediaType.APPLICATION_JSON_VALUE)
public class FiltroController implements FiltroControllerDoc {

    private final FiltroService filtroService;
    private final UsuarioLogado usuarioLogado;

    @Override
    @GetMapping("/anos")
    public List<FiltroResponse> anos() {
        return filtroService.buscarAnos(donoDasParcelas());
    }

    @Override
    @GetMapping("/meses")
    public List<FiltroResponse> meses(@RequestParam String ano) {
        return filtroService.buscarMeses(ano, donoDasParcelas());
    }

    @Override
    @GetMapping("/pessoas")
    public List<FiltroResponse> pessoas(@RequestParam String ano, @RequestParam String mes) {
        List<FiltroResponse> pessoas = filtroService.buscarPessoas(ano, mes);
        if (usuarioLogado.isAdmin()) return pessoas;
        return pessoas.stream().filter(p -> usuarioLogado.podeAcessarNome(p.codigo())).toList();
    }

    @Override
    @GetMapping("/cartoes")
    public List<FiltroResponse> cartoes(@RequestParam String ano,
                                        @RequestParam String mes,
                                        @RequestParam String pessoa) {
        return filtroService.buscarCartoes(ano, mes, usuarioLogado.nomePessoa(pessoa));
    }

    private Long donoDasParcelas() {
        return usuarioLogado.isAdmin() ? null : usuarioLogado.atual().getPessoaId();
    }

    @Override
    @GetMapping("/categorias")
    public List<FiltroResponse> categorias() {
        return filtroService.buscarCategorias();
    }

    @Override
    @GetMapping("/tipos-lancamento")
    public List<TipoDeLancamentoResponse> tiposLancamento() {
        return filtroService.buscarTiposDeLancamentos();
    }
}

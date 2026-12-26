package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.precos.PrecosDtos.PainelPrecos;
import com.kowalski.casaapi.precos.PrecosDtos.PalavraDoAnuncio;
import com.kowalski.casaapi.precos.PrecosDtos.PalavraProibidaInput;
import com.kowalski.casaapi.precos.PrecosDtos.PrecosApagados;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/precos", produces = MediaType.APPLICATION_JSON_VALUE)
public class PrecosController implements PrecosControllerDoc {

    private final PrecosService service;
    private final ComprasDeProdutoService compras;

    @Override
    @GetMapping
    public PainelPrecos painel(@RequestParam(defaultValue = "30") int dias) {
        return service.painel(dias);
    }

    @Override
    @PostMapping(path = "/produtos", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoResponse criar(@RequestBody ProdutoInput dados) {
        return service.criar(dados);
    }

    @Override
    @PutMapping(path = "/produtos/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ProdutoResponse atualizar(@PathVariable long id, @RequestBody ProdutoInput dados) {
        return service.atualizar(id, dados);
    }

    @Override
    @PutMapping(path = "/produtos/{id}/ativo", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ProdutoResponse definirAtivo(@PathVariable long id, @RequestBody ProdutoAtivoInput dados) {
        return service.definirAtivo(id, dados.ativo());
    }

    @Override
    @GetMapping("/produtos/{id}/palavras-do-anuncio")
    public List<PalavraDoAnuncio> palavrasDoAnuncio(@PathVariable long id, @RequestParam String titulo) {
        return service.palavrasDoAnuncio(id, titulo);
    }

    @Override
    @PostMapping(path = "/produtos/{id}/palavras-proibidas", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PrecosApagados proibirPalavra(@PathVariable long id, @RequestBody PalavraProibidaInput dados) {
        return service.proibirPalavra(id, dados.palavra());
    }

    @Override
    @DeleteMapping("/produtos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable long id) {
        service.remover(id);
    }

    @Override
    @GetMapping("/compras")
    public List<CompraDeProduto> compras() {
        return compras.listar();
    }

    @Override
    @PostMapping(path = "/compras", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CompraDeProduto registrarCompra(@RequestBody NovaCompraDeProdutoInput dados) {
        return compras.registrar(dados);
    }

    @Override
    @PutMapping(path = "/compras/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CompraDeProduto atualizarCompra(@PathVariable long id, @RequestBody CompraDeProdutoInput dados) {
        return compras.atualizar(id, dados);
    }

    @Override
    @DeleteMapping("/compras/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desfazerCompra(@PathVariable long id) {
        compras.desfazer(id);
    }
}

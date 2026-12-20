package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.pihole.PiholeDtos.AlteracaoDominio;
import com.kowalski.casaapi.pihole.PiholeDtos.AlteracaoLista;
import com.kowalski.casaapi.pihole.PiholeDtos.Aparelho;
import com.kowalski.casaapi.pihole.PiholeDtos.Bloqueio;
import com.kowalski.casaapi.pihole.PiholeDtos.Dominio;
import com.kowalski.casaapi.pihole.PiholeDtos.FiltroConsultas;
import com.kowalski.casaapi.pihole.PiholeDtos.Lista;
import com.kowalski.casaapi.pihole.PiholeDtos.NovaLista;
import com.kowalski.casaapi.pihole.PiholeDtos.NovoDominio;
import com.kowalski.casaapi.pihole.PiholeDtos.PaginaConsultas;
import com.kowalski.casaapi.pihole.PiholeDtos.PedidoBloqueio;
import com.kowalski.casaapi.pihole.PiholeDtos.Ranking;
import com.kowalski.casaapi.pihole.PiholeDtos.ResultadoAcao;
import com.kowalski.casaapi.pihole.PiholeDtos.Resumo;
import com.kowalski.casaapi.pihole.PiholeDtos.Sistema;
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
@RequestMapping(path = PiholeController.CAMINHO, produces = MediaType.APPLICATION_JSON_VALUE)
public class PiholeController implements PiholeControllerDoc {

    public static final String CAMINHO = "/v1/servidor/pihole";
    private static final String CONSULTAS_POR_PAGINA = "100";

    private final PiholeService piholeService;

    @Override
    @GetMapping("/resumo")
    public Resumo resumo() {
        return piholeService.resumo();
    }

    @Override
    @GetMapping("/ranking")
    public Ranking ranking(@RequestParam(defaultValue = "10") int quantidade) {
        return piholeService.ranking(quantidade);
    }

    @Override
    @GetMapping("/consultas")
    public PaginaConsultas consultas(
            @RequestParam(required = false) String dominio,
            @RequestParam(required = false) String cliente,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String situacao,
            @RequestParam(defaultValue = "0") int inicio,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = CONSULTAS_POR_PAGINA) int quantidade) {
        return piholeService.consultas(new FiltroConsultas(dominio, cliente, tipo, situacao, inicio, cursor, quantidade));
    }

    @Override
    @GetMapping("/aparelhos")
    public List<Aparelho> aparelhos() {
        return piholeService.aparelhos();
    }

    @Override
    @GetMapping("/sistema")
    public Sistema sistema() {
        return piholeService.sistema();
    }

    @Override
    @PutMapping(path = "/bloqueio", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Bloqueio alterarBloqueio(@RequestBody PedidoBloqueio pedido) {
        return piholeService.alterarBloqueio(pedido);
    }

    @Override
    @PostMapping("/listas/atualizar")
    public ResultadoAcao atualizarListas() {
        return piholeService.atualizarListas();
    }

    @Override
    @PostMapping("/dns/reiniciar")
    public ResultadoAcao reiniciarDns() {
        return piholeService.reiniciarDns();
    }

    @Override
    @DeleteMapping("/mensagens/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void apagarMensagem(@PathVariable long id) {
        piholeService.apagarMensagem(id);
    }

    @Override
    @GetMapping("/dominios")
    public List<Dominio> dominios() {
        return piholeService.dominios();
    }

    @Override
    @PostMapping(path = "/dominios", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Dominio adicionarDominio(@RequestBody NovoDominio novo) {
        return piholeService.adicionarDominio(novo);
    }

    @Override
    @PutMapping(path = "/dominios/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Dominio alterarDominio(@PathVariable long id, @RequestBody AlteracaoDominio alteracao) {
        return piholeService.alterarDominio(id, alteracao);
    }

    @Override
    @DeleteMapping("/dominios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerDominio(@PathVariable long id) {
        piholeService.removerDominio(id);
    }

    @Override
    @GetMapping("/listas")
    public List<Lista> listas() {
        return piholeService.listas();
    }

    @Override
    @PostMapping(path = "/listas", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Lista adicionarLista(@RequestBody NovaLista nova) {
        return piholeService.adicionarLista(nova);
    }

    @Override
    @PutMapping(path = "/listas/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Lista alterarLista(@PathVariable long id, @RequestBody AlteracaoLista alteracao) {
        return piholeService.alterarLista(id, alteracao);
    }

    @Override
    @DeleteMapping("/listas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerLista(@PathVariable long id) {
        piholeService.removerLista(id);
    }
}

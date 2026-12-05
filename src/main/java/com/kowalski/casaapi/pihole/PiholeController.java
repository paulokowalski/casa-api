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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@Tag(name = "Pi-hole", description = "Ver e controlar o Pi-hole do servidor (bloqueio, listas, domínios, registro de consultas). Só ADMIN.")
@ApiResponse(responseCode = "503", description = "Pi-hole fora do ar, não configurado ou senha recusada")
public class PiholeController {

    public static final String CAMINHO = "/v1/servidor/pihole";
    private static final String CONSULTAS_POR_PAGINA = "100";

    private final PiholeService piholeService;

    @GetMapping("/resumo")
    @Operation(summary = "Visão geral",
            description = "Estado do bloqueio, consultas e bloqueios das últimas 24 h, aparelhos, domínios nas listas, "
                    + "servidores DNS, consultas por tipo e por situação e o gráfico das 24 h em blocos de 10 minutos.")
    public Resumo resumo() {
        return piholeService.resumo();
    }

    @GetMapping("/ranking")
    @Operation(summary = "Mais consultados, mais bloqueados e aparelhos que mais consultam (24 h)")
    public Ranking ranking(@Parameter(description = "Quantos de cada (1 a 50)") @RequestParam(defaultValue = "10") int quantidade) {
        return piholeService.ranking(quantidade);
    }

    @GetMapping("/consultas")
    @Operation(summary = "Registro de consultas",
            description = "Da mais nova para a mais antiga. Na primeira página não mande `cursor`; nas seguintes, repita o "
                    + "`cursor` devolvido e aumente `inicio`. Domínio e cliente aceitam `*` como coringa.")
    public PaginaConsultas consultas(
            @Parameter(description = "Domínio (ex.: *.google.com)") @RequestParam(required = false) String dominio,
            @Parameter(description = "IP do aparelho") @RequestParam(required = false) String cliente,
            @Parameter(description = "Tipo da consulta (A, AAAA, HTTPS...)") @RequestParam(required = false) String tipo,
            @Parameter(description = "Situação (GRAVITY, REGEX, DENYLIST, FORWARDED, CACHE...)") @RequestParam(required = false) String situacao,
            @Parameter(description = "Posição da primeira consulta da página") @RequestParam(defaultValue = "0") int inicio,
            @RequestParam(required = false) Long cursor,
            @Parameter(description = "Consultas por página (1 a 500)") @RequestParam(defaultValue = CONSULTAS_POR_PAGINA) int quantidade) {
        return piholeService.consultas(new FiltroConsultas(dominio, cliente, tipo, situacao, inicio, cursor, quantidade));
    }

    @GetMapping("/aparelhos")
    @Operation(summary = "Aparelhos da rede", description = "MAC, fabricante, IPs, nomes, primeira vez visto e última consulta.")
    public List<Aparelho> aparelhos() {
        return piholeService.aparelhos();
    }

    @GetMapping("/sistema")
    @Operation(summary = "Sistema do Pi-hole", description = "Versões (e se há atualização), uso, mensagens e banco de consultas.")
    public Sistema sistema() {
        return piholeService.sistema();
    }

    @PutMapping(path = "/bloqueio", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Ligar ou desligar o bloqueio",
            description = "Ao desligar, `segundos` faz o bloqueio voltar sozinho depois desse tempo.")
    @ApiResponse(responseCode = "400", description = "Tempo inválido")
    public Bloqueio alterarBloqueio(@Valid @RequestBody PedidoBloqueio pedido) {
        return piholeService.alterarBloqueio(pedido);
    }

    @PostMapping("/listas/atualizar")
    @Operation(summary = "Atualizar as listas de bloqueio (gravity)",
            description = "Baixa de novo todas as listas. Pode levar alguns minutos; devolve as últimas linhas da saída.")
    @ApiResponse(responseCode = "409", description = "Já há uma atualização rodando")
    public ResultadoAcao atualizarListas() {
        return piholeService.atualizarListas();
    }

    @PostMapping("/dns/reiniciar")
    @Operation(summary = "Reiniciar o DNS do Pi-hole")
    public ResultadoAcao reiniciarDns() {
        return piholeService.reiniciarDns();
    }

    @DeleteMapping("/mensagens/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Apagar uma mensagem de aviso do Pi-hole")
    public void apagarMensagem(@PathVariable long id) {
        piholeService.apagarMensagem(id);
    }

    @GetMapping("/dominios")
    @Operation(summary = "Domínios permitidos e bloqueados (exatos e regex)")
    public List<Dominio> dominios() {
        return piholeService.dominios();
    }

    @PostMapping(path = "/dominios", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Permitir ou bloquear um domínio")
    @ApiResponse(responseCode = "400", description = "Domínio inválido ou já cadastrado")
    public Dominio adicionarDominio(@Valid @RequestBody NovoDominio novo) {
        return piholeService.adicionarDominio(novo);
    }

    @PutMapping(path = "/dominios/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Ativar, desativar ou mudar o comentário de um domínio",
            description = "Sem `comentario`, o comentário atual fica; com `comentario` vazio, ele é apagado.")
    public Dominio alterarDominio(@PathVariable long id, @Valid @RequestBody AlteracaoDominio alteracao) {
        return piholeService.alterarDominio(id, alteracao);
    }

    @DeleteMapping("/dominios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Tirar um domínio da lista")
    public void removerDominio(@PathVariable long id) {
        piholeService.removerDominio(id);
    }

    @GetMapping("/listas")
    @Operation(summary = "Listas de bloqueio e de permissão (adlists)")
    public List<Lista> listas() {
        return piholeService.listas();
    }

    @PostMapping(path = "/listas", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adicionar uma lista", description = "Ela só passa a valer depois de atualizar as listas (gravity).")
    @ApiResponse(responseCode = "400", description = "Endereço inválido ou já cadastrado")
    public Lista adicionarLista(@Valid @RequestBody NovaLista nova) {
        return piholeService.adicionarLista(nova);
    }

    @PutMapping(path = "/listas/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Ativar, desativar ou mudar o comentário de uma lista",
            description = "Sem `comentario`, o comentário atual fica; com `comentario` vazio, ele é apagado.")
    public Lista alterarLista(@PathVariable long id, @Valid @RequestBody AlteracaoLista alteracao) {
        return piholeService.alterarLista(id, alteracao);
    }

    @DeleteMapping("/listas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remover uma lista")
    public void removerLista(@PathVariable long id) {
        piholeService.removerLista(id);
    }
}

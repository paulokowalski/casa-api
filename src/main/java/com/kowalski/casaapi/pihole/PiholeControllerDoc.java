package com.kowalski.casaapi.pihole;

import com.kowalski.casaapi.pihole.PiholeDtos.AlteracaoDominio;
import com.kowalski.casaapi.pihole.PiholeDtos.AlteracaoLista;
import com.kowalski.casaapi.pihole.PiholeDtos.Aparelho;
import com.kowalski.casaapi.pihole.PiholeDtos.Bloqueio;
import com.kowalski.casaapi.pihole.PiholeDtos.Dominio;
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
import java.util.List;

@Tag(name = "Pi-hole", description = "Ver e controlar o Pi-hole do servidor (bloqueio, listas, domínios, registro de consultas). Só ADMIN.")
@ApiResponse(responseCode = "503", description = "Pi-hole fora do ar, não configurado ou senha recusada")
interface PiholeControllerDoc {

    @Operation(summary = "Visão geral",
            description = "Estado do bloqueio, consultas e bloqueios das últimas 24 h, aparelhos, domínios nas listas, "
                    + "servidores DNS, consultas por tipo e por situação e o gráfico das 24 h em blocos de 10 minutos.")
    Resumo resumo();

    @Operation(summary = "Mais consultados, mais bloqueados e aparelhos que mais consultam (24 h)")
    Ranking ranking(@Parameter(description = "Quantos de cada (1 a 50)") int quantidade);

    @Operation(summary = "Registro de consultas",
            description = "Da mais nova para a mais antiga. Na primeira página não mande `cursor`; nas seguintes, repita o "
                    + "`cursor` devolvido e aumente `inicio`. Domínio e cliente aceitam `*` como coringa.")
    PaginaConsultas consultas(@Parameter(description = "Domínio (ex.: *.google.com)") String dominio,
                              @Parameter(description = "IP do aparelho") String cliente,
                              @Parameter(description = "Tipo da consulta (A, AAAA, HTTPS...)") String tipo,
                              @Parameter(description = "Situação (GRAVITY, REGEX, DENYLIST, FORWARDED, CACHE...)") String situacao,
                              @Parameter(description = "Posição da primeira consulta da página") int inicio,
                              Long cursor,
                              @Parameter(description = "Consultas por página (1 a 500)") int quantidade);

    @Operation(summary = "Aparelhos da rede", description = "MAC, fabricante, IPs, nomes, primeira vez visto e última consulta.")
    List<Aparelho> aparelhos();

    @Operation(summary = "Sistema do Pi-hole", description = "Versões (e se há atualização), uso, mensagens e banco de consultas.")
    Sistema sistema();

    @Operation(summary = "Ligar ou desligar o bloqueio",
            description = "Ao desligar, `segundos` faz o bloqueio voltar sozinho depois desse tempo.")
    @ApiResponse(responseCode = "400", description = "Tempo inválido")
    Bloqueio alterarBloqueio(@Valid PedidoBloqueio pedido);

    @Operation(summary = "Atualizar as listas de bloqueio (gravity)",
            description = "Baixa de novo todas as listas. Pode levar alguns minutos; devolve as últimas linhas da saída.")
    @ApiResponse(responseCode = "409", description = "Já há uma atualização rodando")
    ResultadoAcao atualizarListas();

    @Operation(summary = "Reiniciar o DNS do Pi-hole")
    ResultadoAcao reiniciarDns();

    @Operation(summary = "Apagar uma mensagem de aviso do Pi-hole")
    void apagarMensagem(long id);

    @Operation(summary = "Domínios permitidos e bloqueados (exatos e regex)")
    List<Dominio> dominios();

    @Operation(summary = "Permitir ou bloquear um domínio")
    @ApiResponse(responseCode = "400", description = "Domínio inválido ou já cadastrado")
    Dominio adicionarDominio(@Valid NovoDominio novo);

    @Operation(summary = "Ativar, desativar ou mudar o comentário de um domínio",
            description = "Sem `comentario`, o comentário atual fica; com `comentario` vazio, ele é apagado.")
    Dominio alterarDominio(long id, @Valid AlteracaoDominio alteracao);

    @Operation(summary = "Tirar um domínio da lista")
    void removerDominio(long id);

    @Operation(summary = "Listas de bloqueio e de permissão (adlists)")
    List<Lista> listas();

    @Operation(summary = "Adicionar uma lista", description = "Ela só passa a valer depois de atualizar as listas (gravity).")
    @ApiResponse(responseCode = "400", description = "Endereço inválido ou já cadastrado")
    Lista adicionarLista(@Valid NovaLista nova);

    @Operation(summary = "Ativar, desativar ou mudar o comentário de uma lista",
            description = "Sem `comentario`, o comentário atual fica; com `comentario` vazio, ele é apagado.")
    Lista alterarLista(long id, @Valid AlteracaoLista alteracao);

    @Operation(summary = "Remover uma lista")
    void removerLista(long id);
}

package com.kowalski.casaapi.internet;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Tag(name = "Servidor", description = "Saúde do servidor: leitura ao vivo e histórico (gravado a cada minuto). Só ADMIN.")
interface InternetControllerDoc {

    @Operation(summary = "Internet agora",
            description = "Ping (média, jitter, perda) ao roteador, modem, Cloudflare e Google; DNS pelo Pi-hole e direto; "
                    + "IP público e provedor; Pi-hole; interface de rede e o último teste de velocidade. "
                    + "Gravado pelo host a cada minuto; `desatualizado` = arquivo com mais de 3 minutos.")
    @ApiResponse(responseCode = "200", description = "Leitura atual")
    @ApiResponse(responseCode = "503", description = "Arquivo da internet ausente")
    Map<String, Object> agora();

    @Operation(summary = "Internet num dia", description = "Resumo, médias a cada 5 minutos e testes de velocidade do dia.")
    @ApiResponse(responseCode = "200", description = "Histórico do dia")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    InternetResponse.Dia dia(@Parameter(description = "Dia (aaaa-mm-dd); padrão: hoje", example = "2026-11-21") LocalDate data);

    @Operation(summary = "Internet por dia", description = "Resumo de cada dia com amostras, do mais recente ao mais antigo.")
    @ApiResponse(responseCode = "200", description = "Resumo por dia")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    List<InternetResponse.ResumoDia> dias(@Parameter(description = "Primeiro dia; padrão: 29 dias antes de `ate`") LocalDate de,
                                          @Parameter(description = "Último dia; padrão: hoje") LocalDate ate);

    @Operation(summary = "Testes de velocidade", description = "Testes do período, do mais antigo ao mais recente.")
    @ApiResponse(responseCode = "200", description = "Testes")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    List<InternetResponse.TesteVelocidade> velocidade(@Parameter(description = "Primeiro dia; padrão: 29 dias antes de `ate`") LocalDate de,
                                                      @Parameter(description = "Último dia; padrão: hoje") LocalDate ate);
}

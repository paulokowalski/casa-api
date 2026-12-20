package com.kowalski.casaapi.ventilacao;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "Servidor", description = "Saúde do servidor: leitura ao vivo e histórico (gravado a cada minuto). Só ADMIN.")
interface VentilacaoControllerDoc {

    @Operation(summary = "Gravar leitura da ventilação",
            description = "Enviado pelo Home Assistant (X-API-KEY) a cada minuto e quando a tomada das ventoinhas muda. "
                    + "Uma linha por minuto: outra leitura no mesmo minuto substitui a anterior.")
    @ApiResponse(responseCode = "204", description = "Gravada")
    @ApiResponse(responseCode = "400", description = "Estado da tomada inválido")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    void registrar(@Valid VentilacaoResponse.Leitura leitura);

    @Operation(summary = "Ventilação agora",
            description = "Última leitura do HA (tomada, temperaturas, limites), desde quando a tomada está assim e o "
                    + "tempo ligada hoje. `desatualizado` = sem leitura há mais de 3 minutos.")
    @ApiResponse(responseCode = "200", description = "Leitura atual")
    @ApiResponse(responseCode = "503", description = "Sem leituras ou banco indisponível")
    VentilacaoResponse.Agora agora();

    @Operation(summary = "Ventilação num dia", description = "Resumo, períodos ligada e um ponto por minuto (tomada e temperaturas).")
    @ApiResponse(responseCode = "200", description = "Histórico do dia")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    VentilacaoResponse.Dia dia(@Parameter(description = "Dia (aaaa-mm-dd); padrão: hoje", example = "2026-11-21") LocalDate data);

    @Operation(summary = "Ventilação por dia", description = "Tempo ligada por dia (só dias com leitura), do mais recente ao mais antigo.")
    @ApiResponse(responseCode = "200", description = "Resumo por dia")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    List<VentilacaoResponse.ResumoDia> dias(@Parameter(description = "Primeiro dia; padrão: 29 dias antes de `ate`") LocalDate de,
                                            @Parameter(description = "Último dia; padrão: hoje") LocalDate ate);
}

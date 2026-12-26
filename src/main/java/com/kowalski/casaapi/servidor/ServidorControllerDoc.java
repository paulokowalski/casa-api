package com.kowalski.casaapi.servidor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Tag(name = "Servidor", description = "Saúde do servidor: leitura ao vivo e histórico (gravado a cada minuto). Só ADMIN.")
interface ServidorControllerDoc {

    @Operation(summary = "Leitura ao vivo",
            description = "CPU (total e por núcleo), carga, memória, swap, temperaturas, discos, rede e I/O de disco agora.")
    @ApiResponse(responseCode = "200", description = "Leitura atual")
    @ApiResponse(responseCode = "503", description = "Não foi possível ler o sistema")
    ServidorAgoraResponse agora();

    @Operation(summary = "Processos agora (estilo htop)",
            description = "CPU por núcleo, memória, swap, carga, tempo ligado e todos os processos do host com CPU, "
                    + "memória, usuário, estado e container. Na linha de comando, os formatos comuns de senha e token "
                    + "(senha=, --password x, Bearer, usuário:senha@ em URL, mysql -p) saem mascarados. "
                    + "Feito para ser lido a cada 2 segundos.")
    @ApiResponse(responseCode = "200", description = "Leitura atual")
    @ApiResponse(responseCode = "503", description = "Leitura dos processos desligada ou /proc do host indisponível")
    ServidorProcessosResponse processos();

    @Operation(summary = "Status do host",
            description = "Backup (3 cópias), serviços e timers, montagens, inodes, alertas do monitor, erros do kernel, "
                    + "atualizações (apt e Diun), internet/DNS/Tailscale, logins SSH, NPU e Docker (reinícios e espaço). "
                    + "Gravado pelo host a cada minuto; `desatualizado` = arquivo com mais de 5 minutos.")
    @ApiResponse(responseCode = "200", description = "Status atual")
    @ApiResponse(responseCode = "503", description = "Arquivo do host ausente ou desligado")
    Map<String, Object> host();

    @Operation(summary = "Eventos do servidor",
            description = "Logins SSH, backups, alertas, quedas de internet, discos, containers que reiniciaram, acessos pela VPN (Tailscale), kernel e boots. "
                    + "Mais recentes primeiro, até 500.")
    @ApiResponse(responseCode = "200", description = "Eventos do período")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    List<ServidorEventoResponse> eventos(@Parameter(description = "Primeiro dia; padrão: 6 dias antes de `ate`", example = "2026-11-09") LocalDate de,
                                         @Parameter(description = "Último dia; padrão: hoje", example = "2026-11-15") LocalDate ate);

    @Operation(summary = "Quando cada disco enche",
            description = "Crescimento por dia (mediana dos últimos 30 dias) e dias até encher nesse ritmo. Só os discos que estão "
                    + "crescendo, com 7 dias medidos ou mais e medição de hoje ou de ontem.")
    @ApiResponse(responseCode = "200", description = "Discos que estão enchendo (vazio se nenhum cresce)")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    List<ServidorPrevisaoDiscoResponse> previsaoDosDiscos();

    @Operation(summary = "Histórico de um dia",
            description = "Mínimo, média e máximo do dia, médias a cada 5 minutos e o espaço dos discos.")
    @ApiResponse(responseCode = "200", description = "Histórico do dia (vazio se não houver amostras)")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    ServidorDiaResponse dia(@Parameter(description = "Dia (aaaa-mm-dd); padrão: hoje", example = "2026-11-15") LocalDate data);

    @Operation(summary = "Estatísticas diárias",
            description = "Um item por dia com amostras, do mais recente para o mais antigo. Até 366 dias por consulta.")
    @ApiResponse(responseCode = "200", description = "Estatísticas por dia")
    @ApiResponse(responseCode = "503", description = "Banco do monitoramento indisponível")
    List<ServidorResumoDiaResponse> dias(@Parameter(description = "Primeiro dia; padrão: 29 dias antes de `ate`", example = "2026-10-17") LocalDate de,
                                         @Parameter(description = "Último dia; padrão: hoje", example = "2026-11-15") LocalDate ate);
}

package com.kowalski.casaapi.servidor;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Processos do servidor agora, no estilo do htop")
public record ServidorProcessosResponse(
        @Schema(description = "Momento da leitura") LocalDateTime lidoEm,
        @Schema(description = "Uso de CPU total (%)") double cpuPct,
        @Schema(description = "Uso de cada núcleo (%)") List<Double> nucleosPct,
        @Schema(description = "Memória total (bytes)") long memoriaTotal,
        @Schema(description = "Memória usada pelos programas (bytes)") long memoriaUsada,
        @Schema(description = "Memória em buffers e cache (bytes)") long memoriaCache,
        @Schema(description = "Swap total (bytes)") long swapTotal,
        @Schema(description = "Swap usada (bytes)") long swapUsada,
        @Schema(description = "Carga média de 1, 5 e 15 minutos") List<Double> carga,
        @Schema(description = "Tempo ligado (segundos)") long uptimeSegundos,
        @Schema(description = "Quantidade de processos") int tarefas,
        @Schema(description = "Quantidade de threads") int threads,
        @Schema(description = "Processos rodando agora (estado R)") int rodando,
        @Schema(description = "Processos, do que mais usa CPU para o que menos usa") List<Processo> processos) {

    @Schema(description = "Um processo")
    public record Processo(
            int pid,
            int ppid,
            @Schema(description = "Usuário dono") String usuario,
            @Schema(description = "Nome do programa") String nome,
            @Schema(description = "Linha de comando (formatos comuns de senha e token mascarados); nulo nos do kernel") String comando,
            @Schema(description = "Container Docker do processo, se houver") String container,
            @Schema(description = "Estado: R rodando, S dormindo, D esperando disco, Z zumbi, T parado, I ocioso") String estado,
            @Schema(description = "CPU (%; 100 = um núcleo inteiro)") double cpuPct,
            @Schema(description = "Memória (% da total)") double memoriaPct,
            @Schema(description = "Memória residente (bytes)") long memoriaBytes,
            @Schema(description = "Memória virtual (bytes)") long virtualBytes,
            int prioridade,
            int nice,
            int threads,
            @Schema(description = "Tempo de CPU acumulado (segundos)") double tempoCpuSegundos,
            @Schema(description = "Thread do kernel") boolean kernel) {
    }
}

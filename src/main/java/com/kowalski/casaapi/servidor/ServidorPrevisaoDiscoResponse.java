package com.kowalski.casaapi.servidor;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Quando um disco enche no ritmo atual")
public record ServidorPrevisaoDiscoResponse(
        @Schema(description = "Nome configurado em monitor.discos", example = "Mídia") String nome,
        @Schema(description = "Quanto o disco cresce por dia (bytes)", example = "2147483648") long crescimentoPorDia,
        @Schema(description = "Dias inteiros até encher; 0 = já está cheio ou enche hoje", example = "45") long diasParaEncher) { }

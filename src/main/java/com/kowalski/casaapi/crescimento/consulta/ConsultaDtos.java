package com.kowalski.casaapi.crescimento.consulta;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public final class ConsultaDtos {

    private ConsultaDtos() {
    }

    @Schema(description = "Consulta a marcar ou remarcar")
    public record ConsultaInput(@NotNull(message = "Informe a data")
                                @FutureOrPresent(message = "A consulta não pode ser marcada para uma data que já passou")
                                @Schema(example = "2027-01-10", requiredMode = Schema.RequiredMode.REQUIRED) LocalDate data,
                                @Schema(description = "Opcional", example = "14:30") LocalTime hora,
                                @Size(max = 80, message = "O profissional ou local pode ter até {max} caracteres")
                                @Schema(description = "Opcional", example = "Pediatra, UBS Centro") String profissional) {

        public ConsultaInput {
            if (profissional != null) profissional = profissional.isBlank() ? null : profissional.strip();
        }
    }

    @Schema(description = "Consulta marcada, ainda sem registro no diário")
    public record ConsultaResponse(UUID id, LocalDate data, LocalTime hora, String profissional,
                                   @Schema(description = "Veio do retorno de outra consulta") boolean retorno,
                                   @Schema(description = "Dias até a data (negativo = já passou)") int dias) {
    }

    @Schema(description = "Pergunta para levar à consulta")
    public record PerguntaInput(@NotBlank(message = "Escreva a pergunta")
                                @Size(max = 300, message = "A pergunta pode ter até {max} caracteres") String texto,
                                @Schema(description = "Já foi feita na consulta; sem informar, não") Boolean feita) {

        public PerguntaInput {
            if (texto != null) texto = texto.strip();
            feita = Boolean.TRUE.equals(feita);
        }
    }

    @Schema(description = "Pergunta para levar à consulta")
    public record PerguntaResponse(UUID id, String texto, boolean feita) {

        static PerguntaResponse de(PerguntaDaConsulta p) {
            return new PerguntaResponse(p.getId(), p.getTexto(), p.isFeita());
        }
    }
}

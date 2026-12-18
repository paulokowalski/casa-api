package com.kowalski.casaapi.crescimento.exame;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class ExameDtos {

    private ExameDtos() {
    }

    public record ExameInput(@NotBlank(message = "Dê um nome ao exame (ex.: Hemograma)")
                             @Size(max = ExameService.MAX_TITULO, message = "O nome do exame pode ter até {max} caracteres") String titulo,
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @NotNull(message = "Informe a data do exame")
                             @PastOrPresent(message = "A data do exame não pode ser no futuro") LocalDate data,
                             @Size(max = ExameService.MAX_OBSERVACAO, message = "A observação pode ter até {max} caracteres")
                             String observacao) {

        public ExameInput {
            titulo = titulo == null ? null : titulo.strip();
            observacao = observacao == null ? null : observacao.strip();
        }
    }

    public record ExameResponse(UUID id, UUID criancaId, String titulo, LocalDate data, String observacao,
                                String nomeArquivo, TipoExame tipo, long bytes, Instant criadoEm, boolean jaExistia) {
    }

    public record ArquivoExame(org.springframework.core.io.Resource conteudo, TipoExame tipo, String nomeArquivo) {
    }
}

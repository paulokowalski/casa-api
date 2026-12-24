package com.kowalski.casaapi.agenda;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

public final class AgendaDtos {

    private AgendaDtos() {
    }

    public enum TipoItem { COMPROMISSO, CONTA, FATURA, CONSULTA, VACINA, MESVERSARIO, GOOGLE, FERIADO, CUIDADO }

    @Schema(description = "Compromisso marcado pelo usuário")
    public record CompromissoInput(@Schema(example = "Dentista", requiredMode = Schema.RequiredMode.REQUIRED)
                                   @NotBlank(message = "Informe o que é o compromisso")
                                   @Size(max = 100, message = "O título pode ter até {max} caracteres") String titulo,
                                   @Schema(example = "2026-12-15", requiredMode = Schema.RequiredMode.REQUIRED)
                                   @NotNull(message = "Informe a data") LocalDate data,
                                   @Schema(description = "Opcional", example = "14:30") LocalTime hora,
                                   @Size(max = 120, message = "O local pode ter até {max} caracteres") String local,
                                   @Size(max = 1000, message = "A observação pode ter até {max} caracteres") String observacao,
                                   @Schema(description = "Quando avisar no Telegram (padrão NO_DIA, às 8h)") Alerta alerta,
                                   @Schema(description = "Último dia, para um compromisso de vários dias (férias); vazio = um dia só",
                                           example = "2027-01-10") LocalDate dataFim,
                                   @Schema(description = "Repete toda semana, mês ou ano a partir da data (padrão NAO)") Repeticao repeticao,
                                   @Schema(description = "Última data da repetição; vazio = sem fim", example = "2027-12-31")
                                   LocalDate repetirAte) {

        public CompromissoInput {
            titulo = titulo == null ? null : titulo.strip();
            local = local == null ? null : local.strip();
            observacao = observacao == null ? null : observacao.strip();
        }

        public CompromissoInput(String titulo, LocalDate data, LocalTime hora, String local, String observacao, Alerta alerta) {
            this(titulo, data, hora, local, observacao, alerta, null, null, null);
        }

        public CompromissoInput(String titulo, LocalDate data, LocalTime hora, String local, String observacao, Alerta alerta,
                                LocalDate dataFim) {
            this(titulo, data, hora, local, observacao, alerta, dataFim, null, null);
        }
    }

    @Schema(description = "Item da agenda: compromisso marcado ou vindo de contas, cartão e Crescimento")
    public record ItemAgenda(@Schema(description = "Identifica o item (ex.: conta:<id>)") String chave,
                             TipoItem tipo, LocalDate data, LocalTime hora, String titulo, String detalhe, String local,
                             @Schema(description = "Contas e fatura") BigDecimal valor,
                             @Schema(description = "Concluído, pago ou realizado") boolean concluido,
                             @Schema(description = "Só em COMPROMISSO") UUID compromissoId,
                             @Schema(description = "Só em COMPROMISSO") Alerta alerta,
                             @Schema(description = "Tela onde ver ou resolver") String link,
                             @Schema(description = "Último dia, se o item dura vários dias (data é o primeiro, e hora, a do início)") LocalDate dataFim,
                             @Schema(description = "Só em COMPROMISSO: se repete (data é a desta ocorrência)") Repeticao repeticao,
                             @Schema(description = "Só em COMPROMISSO que se repete: a primeira data") LocalDate repeteDesde,
                             @Schema(description = "Só em COMPROMISSO que se repete: a última data, se tiver") LocalDate repetirAte,
                             @JsonIgnore LocalDateTime marcadoEm) {

        public ItemAgenda(String chave, TipoItem tipo, LocalDate data, LocalTime hora, String titulo, String detalhe, String local,
                          BigDecimal valor, boolean concluido, UUID compromissoId, Alerta alerta, String link) {
            this(chave, tipo, data, hora, titulo, detalhe, local, valor, concluido, compromissoId, alerta, link, null);
        }

        public ItemAgenda(String chave, TipoItem tipo, LocalDate data, LocalTime hora, String titulo, String detalhe, String local,
                          BigDecimal valor, boolean concluido, UUID compromissoId, Alerta alerta, String link, LocalDate dataFim) {
            this(chave, tipo, data, hora, titulo, detalhe, local, valor, concluido, compromissoId, alerta, link, dataFim,
                    null, null, null, null);
        }
    }

    @Schema(description = "Configuração da agenda do usuário")
    public record ConfiguracaoAgenda(@Schema(description = "Id do chat do Telegram para os alertas") String telegramChatId,
                                     @Schema(description = "O bot do Telegram está configurado no servidor") boolean telegramDisponivel) {
    }

    public record ConfiguracaoInput(String telegramChatId) {
    }
}

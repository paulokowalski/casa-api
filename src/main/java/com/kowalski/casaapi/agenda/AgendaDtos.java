package com.kowalski.casaapi.agenda;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public final class AgendaDtos {

    private AgendaDtos() {
    }

    public enum TipoItem { COMPROMISSO, CONTA, FATURA, CONSULTA, VACINA, MESVERSARIO, GOOGLE, FERIADO }

    @Schema(description = "Compromisso marcado pelo usuário")
    public record CompromissoInput(@Schema(example = "Dentista") String titulo,
                                   @Schema(example = "2026-12-15") LocalDate data,
                                   @Schema(description = "Opcional", example = "14:30") LocalTime hora,
                                   String local, String observacao,
                                   @Schema(description = "Quando avisar no Telegram (padrão NO_DIA, às 8h)") Alerta alerta,
                                   @Schema(description = "Último dia, para um compromisso de vários dias (férias); vazio = um dia só",
                                           example = "2027-01-10") LocalDate dataFim) {

        public CompromissoInput(String titulo, LocalDate data, LocalTime hora, String local, String observacao, Alerta alerta) {
            this(titulo, data, hora, local, observacao, alerta, null);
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
                             @Schema(description = "Último dia, se o item dura vários dias (data é o primeiro)") LocalDate dataFim) {

        public ItemAgenda(String chave, TipoItem tipo, LocalDate data, LocalTime hora, String titulo, String detalhe, String local,
                          BigDecimal valor, boolean concluido, UUID compromissoId, Alerta alerta, String link) {
            this(chave, tipo, data, hora, titulo, detalhe, local, valor, concluido, compromissoId, alerta, link, null);
        }
    }

    @Schema(description = "Configuração da agenda do usuário")
    public record ConfiguracaoAgenda(@Schema(description = "Id do chat do Telegram para os alertas") String telegramChatId,
                                     @Schema(description = "O bot do Telegram está configurado no servidor") boolean telegramDisponivel) {
    }

    public record ConfiguracaoInput(String telegramChatId) {
    }
}

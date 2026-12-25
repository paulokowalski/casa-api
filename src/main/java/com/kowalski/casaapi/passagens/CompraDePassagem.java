package com.kowalski.casaapi.passagens;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CompraDePassagem(
        long id,
        @Schema(description = "Nome da rota; continua aqui se a rota for removida") String rota,
        String origem, String destino, LocalDate ida, LocalDate volta, String companhia, BigDecimal valorPago,
        @Schema(description = "Média de 30 dias do trecho no dia da compra (nula = poucas buscas)") Integer mediaDaEpoca,
        OffsetDateTime compradaEm,
        @Schema(description = "O compromisso da viagem está na Agenda de quem está vendo") boolean naMinhaAgenda,
        @JsonIgnore UUID compromissoId, @JsonIgnore Viagem viagemNaAgenda) {

    Viagem viagem() {
        return new Viagem(origem, destino, ida, volta);
    }
}

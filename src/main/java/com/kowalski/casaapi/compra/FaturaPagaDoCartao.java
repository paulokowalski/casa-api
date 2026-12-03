package com.kowalski.casaapi.compra;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "cartao_fatura_paga")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class FaturaPagaDoCartao {

    @EmbeddedId
    private Id id;

    @Column(name = "data_pagamento", nullable = false)
    private LocalDate dataPagamento;

    @Embeddable
    public record Id(
            @Column(name = "cartao_id", nullable = false) UUID cartaoId,
            @Column(nullable = false) LocalDate competencia) implements Serializable {
    }
}

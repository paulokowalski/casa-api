package com.kowalski.casaapi.fatura;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDate;

@Entity
@Table(name = "fatura_paga")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FaturaPaga {

    @EmbeddedId
    private Id id;

    @Column(name = "data_pagamento", nullable = false)
    private LocalDate dataPagamento;

    @Embeddable
    public record Id(
            @Column(name = "pessoa_id", nullable = false) Long pessoaId,
            @Column(nullable = false) LocalDate competencia) implements Serializable {
    }
}

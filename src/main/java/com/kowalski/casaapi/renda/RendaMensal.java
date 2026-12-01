package com.kowalski.casaapi.renda;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "renda_mensal")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RendaMensal {

    @EmbeddedId
    private Id id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Embeddable
    public record Id(
            @Column(name = "pessoa_id", nullable = false) Long pessoaId,
            @Column(nullable = false) LocalDate competencia) implements Serializable {
    }
}

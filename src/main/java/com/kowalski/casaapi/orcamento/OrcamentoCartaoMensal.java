package com.kowalski.casaapi.orcamento;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "orcamento_cartao_mensal")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class OrcamentoCartaoMensal {

    @EmbeddedId
    private Id id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    public boolean temValor() {
        return valor.signum() > 0;
    }

    @Embeddable
    public record Id(
            @Column(name = "pessoa_id", nullable = false) Long pessoaId,
            @Column(nullable = false) LocalDate competencia) implements Serializable {
    }
}

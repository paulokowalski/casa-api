package com.kowalski.casaapi.geracao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "geracao_solar_mensal")
public class GeracaoSolarMensal {

    @Id
    private LocalDate mes;

    @Column(name = "energia_kwh", nullable = false, precision = 9, scale = 2)
    private BigDecimal energiaKwh;

    @Column(name = "importado_em", nullable = false)
    private Instant importadoEm;

    @Override
    public boolean equals(Object o) {
        return o instanceof GeracaoSolarMensal outra && Objects.equals(mes, outra.mes);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(mes);
    }
}

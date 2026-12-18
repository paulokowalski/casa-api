package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "geracao_solar_mensal")
public class GeracaoSolarMensal {

    static final BigDecimal ENERGIA_MAXIMA_KWH = new BigDecimal("9999999.99");

    @Id
    private LocalDate mes;

    @Column(name = "energia_kwh", nullable = false, precision = 9, scale = 2)
    private BigDecimal energiaKwh;

    @Column(name = "importado_em", nullable = false)
    private Instant importadoEm;

    static GeracaoSolarMensal nova(YearMonth mes, BigDecimal energiaKwh, Instant agora) {
        var geracao = new GeracaoSolarMensal();
        geracao.mes = mes.atDay(1);
        geracao.atualizar(energiaKwh, agora);
        return geracao;
    }

    static BigDecimal arredondada(BigDecimal energiaKwh) {
        return energiaKwh.setScale(2, RoundingMode.HALF_UP);
    }

    void atualizar(BigDecimal energiaKwh, Instant agora) {
        BigDecimal arredondada = arredondada(energiaKwh);
        if (arredondada.signum() <= 0) throw new RegraDeNegocioException("A energia do mês precisa ser maior que zero");
        if (arredondada.compareTo(ENERGIA_MAXIMA_KWH) > 0)
            throw new RegraDeNegocioException("A energia do mês passa do máximo de " + ENERGIA_MAXIMA_KWH.toPlainString() + " kWh");
        this.energiaKwh = arredondada;
        this.importadoEm = agora;
    }

    YearMonth competencia() {
        return YearMonth.from(mes);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof GeracaoSolarMensal outra && Objects.equals(mes, outra.mes);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(mes);
    }
}

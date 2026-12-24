package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.Regra;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "sistema_solar")
public class SistemaSolar {

    static final short ID = 1;
    static final BigDecimal CUSTO_MAXIMO = new BigDecimal("9999999999.99");
    static final LocalDate INSTALACAO_MAIS_ANTIGA = LocalDate.of(2000, 1, 1);

    @Id
    private Short id;

    @Column(precision = 12, scale = 2)
    private BigDecimal custo;

    @Column(name = "instalado_em")
    private LocalDate instaladoEm;

    static SistemaSolar novo() {
        var sistema = new SistemaSolar();
        sistema.id = ID;
        return sistema;
    }

    void definir(BigDecimal custo, LocalDate instaladoEm, LocalDate hoje) {
        BigDecimal arredondado = custo == null ? null : custo.setScale(2, RoundingMode.HALF_UP);
        Regra.exigir(arredondado == null || arredondado.signum() > 0, "O custo do sistema precisa ser maior que zero");
        Regra.exigir(arredondado == null || arredondado.compareTo(CUSTO_MAXIMO) <= 0,
                "O custo do sistema passa do máximo de " + CUSTO_MAXIMO.toPlainString());
        Regra.exigir(instaladoEm == null || !instaladoEm.isAfter(hoje), "A data da instalação não pode ser no futuro");
        Regra.exigir(instaladoEm == null || !instaladoEm.isBefore(INSTALACAO_MAIS_ANTIGA),
                "A data da instalação precisa ser a partir de " + INSTALACAO_MAIS_ANTIGA.getYear());
        this.custo = arredondado;
        this.instaladoEm = instaladoEm;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SistemaSolar outro && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}

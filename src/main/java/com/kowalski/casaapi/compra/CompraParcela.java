package com.kowalski.casaapi.compra;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Builder
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "compra_parcela")
public class CompraParcela {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "compra_id")
    private Compra compra;

    @Column(name = "numero")
    private Integer numeroParcela;

    @Column(name = "valor")
    private BigDecimal valorParcela;

    @Column(name = "data")
    private LocalDate dataParcela;

    public boolean isUltimaParcela() {
        return this.getCompra().getNumeroParcelas().equals(this.getNumeroParcela());
    }

    public BigDecimal valorQueFalta() {
        if (isUltimaParcela()) return BigDecimal.ZERO.setScale(2);
        return compra.valorDaParcelaSemSobra()
                .multiply(BigDecimal.valueOf(compra.getNumeroParcelas() - numeroParcela));
    }
}

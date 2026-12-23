package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "monitoramento", name = "veiculo_cuidado_feito")
public class CuidadoFeito {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID cuidadoId;

    @Column(nullable = false)
    private LocalDate data;

    @Column(precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm;

    public static CuidadoFeito novo(UUID cuidadoId, FeitoInput dados, Instant agora) {
        var feito = new CuidadoFeito();
        feito.cuidadoId = cuidadoId;
        feito.criadoEm = agora;
        feito.alterar(dados);
        return feito;
    }

    public void alterar(FeitoInput dados) {
        data = dados.data();
        valor = dados.valor();
    }

    @Override
    public boolean equals(Object outro) {
        return this == outro || outro instanceof CuidadoFeito f && id != null && id.equals(f.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}

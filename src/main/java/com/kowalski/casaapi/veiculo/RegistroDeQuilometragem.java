package com.kowalski.casaapi.veiculo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "monitoramento", name = "veiculo_quilometragem")
public class RegistroDeQuilometragem {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID veiculoId;

    private LocalDate data;

    @Column(nullable = false)
    private int km;

    @Column(nullable = false)
    private Instant criadoEm;

    public static RegistroDeQuilometragem novo(UUID veiculoId, LocalDate data, int km, Instant agora) {
        var registro = new RegistroDeQuilometragem();
        registro.veiculoId = veiculoId;
        registro.data = data;
        registro.km = km;
        registro.criadoEm = agora;
        return registro;
    }

    @Override
    public boolean equals(Object outro) {
        return this == outro || outro instanceof RegistroDeQuilometragem r && id != null && id.equals(r.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}

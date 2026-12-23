package com.kowalski.casaapi.crescimento.marco;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "crescimento", name = "marco_atingido")
public class MarcoAtingido {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false, length = 20)
    private String marcoId;

    private LocalDate atingidoEm;

    @Column(length = 500)
    private String nota;

    private Long marcadoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static MarcoAtingido novo(UUID criancaId, String marcoId, Long marcadoPor, Instant agora) {
        MarcoAtingido m = new MarcoAtingido();
        m.criancaId = criancaId;
        m.marcoId = marcoId;
        m.marcadoPor = marcadoPor;
        m.criadoEm = agora;
        return m;
    }

    public void marcar(LocalDate atingidoEm, String nota, Instant agora) {
        this.atingidoEm = atingidoEm;
        this.nota = nota;
        this.atualizadoEm = agora;
    }

    public void marcarSemData(Instant agora) {
        marcar(null, null, agora);
    }
}

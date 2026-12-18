package com.kowalski.casaapi.crescimento.familia;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "crescimento", name = "familia_membro")
public class FamiliaMembro {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID familiaId;

    @Column(nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private PapelFamilia papel;

    @Column(nullable = false)
    private Instant criadoEm;

    public static FamiliaMembro novo(UUID familiaId, Long usuarioId, PapelFamilia papel, Instant agora) {
        FamiliaMembro m = new FamiliaMembro();
        m.familiaId = familiaId;
        m.usuarioId = usuarioId;
        m.papel = papel;
        m.criadoEm = agora;
        return m;
    }

    public void mudarPapel(PapelFamilia papel) {
        this.papel = papel;
    }
}

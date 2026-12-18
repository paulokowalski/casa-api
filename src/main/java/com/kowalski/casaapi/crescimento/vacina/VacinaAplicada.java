package com.kowalski.casaapi.crescimento.vacina;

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
@Table(schema = "crescimento", name = "vacina_aplicada")
public class VacinaAplicada {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false, length = 40)
    private String vacinaId;

    @Column(length = 80)
    private String nome;

    @Column(nullable = false)
    private LocalDate aplicadaEm;

    @Column(length = 40)
    private String lote;

    @Column(length = 80)
    private String local;

    private Long registradoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static VacinaAplicada nova(UUID criancaId, String vacinaId, Long registradoPor, Instant agora) {
        VacinaAplicada v = new VacinaAplicada();
        v.criancaId = criancaId;
        v.vacinaId = vacinaId;
        v.registradoPor = registradoPor;
        v.criadoEm = agora;
        return v;
    }

    public void registrarAplicacao(String nome, LocalDate aplicadaEm, String lote, String local, Instant agora) {
        this.nome = nome;
        this.aplicadaEm = aplicadaEm;
        this.lote = vazioViraNulo(lote);
        this.local = vazioViraNulo(local);
        this.atualizadoEm = agora;
    }

    private static String vazioViraNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto;
    }
}

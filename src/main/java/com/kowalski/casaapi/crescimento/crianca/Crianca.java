package com.kowalski.casaapi.crescimento.crianca;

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
@Table(schema = "crescimento", name = "crianca")
public class Crianca {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID familiaId;

    @Column(nullable = false, length = 60)
    private String nome;

    @Column(nullable = false)
    private LocalDate nascimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 1)
    private Sexo sexo;

    private Double idadeGestacionalSemanas;

    private Double pesoNascerKg;

    private Double comprimentoNascerCm;

    private Double perimetroNascerCm;

    private UUID fotoId;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static Crianca nova(UUID familiaId, Instant agora) {
        Crianca c = new Crianca();
        c.familiaId = familiaId;
        c.criadoEm = agora;
        c.atualizadoEm = agora;
        return c;
    }

    public void alterarDados(CriancaDtos.CriancaInput d, Instant agora) {
        nome = d.nome();
        nascimento = d.nascimento();
        sexo = d.sexo();
        idadeGestacionalSemanas = d.idadeGestacionalSemanas();
        pesoNascerKg = d.pesoNascerKg();
        comprimentoNascerCm = d.comprimentoNascerCm();
        perimetroNascerCm = d.perimetroNascerCm();
        atualizadoEm = agora;
    }

    public void trocarFoto(UUID fotoId) {
        this.fotoId = fotoId;
    }

    public void tirarFoto() {
        fotoId = null;
    }
}

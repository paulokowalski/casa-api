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
@Table(schema = "crescimento", name = "familia")
public class Familia {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 80)
    private String nome;

    @Column(nullable = false)
    private Instant criadoEm;

    public static Familia nova(String nome, Instant agora) {
        Familia f = new Familia();
        f.nome = nome;
        f.criadoEm = agora;
        return f;
    }
}

package com.kowalski.casaapi.categoria;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Builder
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Categorias {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String nome;

    @Enumerated(EnumType.STRING)
    private GrupoDeOrcamento grupoOrcamento;

    public void classificar(GrupoDeOrcamento grupo) {
        this.grupoOrcamento = grupo;
    }
}

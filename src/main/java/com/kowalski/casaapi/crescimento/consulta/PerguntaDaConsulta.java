package com.kowalski.casaapi.crescimento.consulta;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "crescimento", name = "pergunta_consulta")
public class PerguntaDaConsulta {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false, length = 300)
    private String texto;

    @Column(nullable = false)
    private boolean feita;

    private Long criadoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    public static PerguntaDaConsulta nova(UUID criancaId, Long criadoPor, Instant agora) {
        PerguntaDaConsulta p = new PerguntaDaConsulta();
        p.criancaId = criancaId;
        p.criadoPor = criadoPor;
        p.criadoEm = agora;
        return p;
    }

    public void escrever(String texto, boolean feita) {
        this.texto = texto;
        this.feita = feita;
    }
}

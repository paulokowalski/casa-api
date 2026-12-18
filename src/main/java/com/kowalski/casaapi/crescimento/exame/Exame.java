package com.kowalski.casaapi.crescimento.exame;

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
@Table(schema = "crescimento", name = "exame")
public class Exame {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID familiaId;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false, length = 120)
    private String titulo;

    @Column(nullable = false)
    private LocalDate data;

    @Column(length = 1000)
    private String observacao;

    @Column(nullable = false, length = 200)
    private String nomeArquivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private TipoExame tipo;

    @Column(nullable = false, length = 200)
    private String chave;

    @Column(nullable = false)
    private Long bytes;

    @Column(nullable = false, length = 64)
    private String sha256;

    private Long enviadoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    public static Exame enviado(UUID familiaId, UUID criancaId, Long enviadoPor, Instant agora) {
        Exame e = new Exame();
        e.familiaId = familiaId;
        e.criancaId = criancaId;
        e.enviadoPor = enviadoPor;
        e.criadoEm = agora;
        return e;
    }

    public void anexar(String nomeArquivo, TipoExame tipo, String chave, long bytes, String sha256) {
        this.nomeArquivo = nomeArquivo;
        this.tipo = tipo;
        this.chave = chave;
        this.bytes = bytes;
        this.sha256 = sha256;
    }

    public void descrever(String titulo, LocalDate data, String observacao) {
        this.titulo = titulo;
        this.data = data;
        this.observacao = observacao == null || observacao.isEmpty() ? null : observacao;
    }
}

package com.kowalski.casaapi.crescimento.foto;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "crescimento", name = "foto")
public class Foto {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID familiaId;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false, length = 200)
    private String chave;

    @Column(nullable = false)
    private Integer largura;

    @Column(nullable = false)
    private Integer altura;

    @Column(nullable = false)
    private Long bytes;

    @Column(nullable = false, length = 64)
    private String sha256;

    private LocalDateTime tiradaEm;

    private Long enviadaPor;

    private UUID registroId;

    private Short ordem;

    @Column(name = "criado_em", nullable = false)
    private Instant criadaEm;

    public static Foto enviada(UUID familiaId, UUID criancaId, Long enviadaPor, Instant agora) {
        Foto f = new Foto();
        f.familiaId = familiaId;
        f.criancaId = criancaId;
        f.enviadaPor = enviadaPor;
        f.criadaEm = agora;
        return f;
    }

    public void arquivar(String chave, ProcessadorImagem.ImagemProcessada imagem, long bytes, String sha256) {
        this.chave = chave;
        this.largura = imagem.largura();
        this.altura = imagem.altura();
        this.tiradaEm = imagem.tiradaEm();
        this.bytes = bytes;
        this.sha256 = sha256;
    }

    public void colocarNoRegistro(UUID registroId, int ordem) {
        this.registroId = registroId;
        this.ordem = (short) ordem;
    }

    public void tirarDoRegistro() {
        registroId = null;
        ordem = null;
    }
}

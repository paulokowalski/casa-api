package com.kowalski.casaapi.crescimento.diario;

import java.util.Objects;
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
@Table(schema = "crescimento", name = "registro")
public class Registro {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false)
    private LocalDate data;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoRegistro tipo;

    @Column(length = 3000)
    private String texto;

    @Column(length = 80)
    private String profissional;

    private LocalDate proximaConsulta;

    @Column(nullable = false)
    private boolean retornoRealizado;

    @Column(length = 40)
    private String albumChave;

    @Column(length = 50)
    private String albumTitulo;

    private UUID medicaoId;

    private Long criadoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static Registro novo(UUID criancaId, Long criadoPor, Instant agora) {
        Registro r = new Registro();
        r.criancaId = criancaId;
        r.criadoPor = criadoPor;
        r.criadoEm = agora;
        r.atualizadoEm = agora;
        return r;
    }

    public void descrever(ConteudoDoRegistro conteudo, UUID medicaoId, Instant agora) {
        if (!Objects.equals(proximaConsulta, conteudo.proximaConsulta())) retornoRealizado = false;
        data = conteudo.data();
        tipo = conteudo.tipo();
        texto = conteudo.texto();
        profissional = conteudo.profissional();
        proximaConsulta = conteudo.proximaConsulta();
        albumChave = conteudo.albumChave();
        albumTitulo = conteudo.albumTitulo();
        this.medicaoId = medicaoId;
        atualizadoEm = agora;
    }

    public void marcarRetornoRealizado() {
        retornoRealizado = true;
    }
}

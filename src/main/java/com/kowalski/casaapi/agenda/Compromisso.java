package com.kowalski.casaapi.agenda;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Getter
@Table(name = "compromisso")
public class Compromisso {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "pessoa_id", nullable = false)
    private Long pessoaId;

    @Column(nullable = false, length = 100)
    private String titulo;

    @Column(nullable = false)
    private LocalDate data;

    @Column(name = "data_fim")
    private LocalDate dataFim;

    private LocalTime hora;

    @Column(length = 120)
    private String local;

    @Column(length = 1000)
    private String observacao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Alerta alerta = Alerta.NO_DIA;

    @Column(nullable = false)
    private boolean concluido;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm = Instant.now();

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm = Instant.now();

    protected Compromisso() {
    }

    public static Compromisso novo(Long pessoaId) {
        Compromisso c = new Compromisso();
        c.pessoaId = pessoaId;
        return c;
    }

    public void definir(String titulo, LocalDate data, LocalDate dataFim, LocalTime hora, String local, String observacao,
                        Alerta alerta) {
        this.titulo = titulo;
        this.data = data;
        this.dataFim = dataFim;
        this.hora = hora;
        this.local = local;
        this.observacao = observacao;
        this.alerta = alerta == null ? Alerta.NO_DIA : alerta;
        atualizadoEm = Instant.now();
    }

    public void marcarConcluido(boolean concluido) {
        this.concluido = concluido;
        atualizadoEm = Instant.now();
    }

    public boolean ehDe(Long pessoaId) {
        return this.pessoaId.equals(pessoaId);
    }
}

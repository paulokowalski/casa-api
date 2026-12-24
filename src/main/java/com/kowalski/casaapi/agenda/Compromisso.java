package com.kowalski.casaapi.agenda;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Repeticao repeticao = Repeticao.NAO;

    @Column(name = "repetir_ate")
    private LocalDate repetirAte;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected Compromisso() {
    }

    public static Compromisso novo(Long pessoaId, Instant agora) {
        Compromisso c = new Compromisso();
        c.pessoaId = pessoaId;
        c.criadoEm = agora;
        c.atualizadoEm = agora;
        return c;
    }

    public void alteradoEm(Instant agora) {
        atualizadoEm = agora;
    }

    public void definir(String titulo, LocalDate data, LocalDate dataFim, LocalTime hora, String local, String observacao,
                        Alerta alerta) {
        definir(titulo, data, dataFim, hora, local, observacao, alerta, Repeticao.NAO, null);
    }

    public void definir(String titulo, LocalDate data, LocalDate dataFim, LocalTime hora, String local, String observacao,
                        Alerta alerta, Repeticao repeticao, LocalDate repetirAte) {
        this.repeticao = repeticao == null ? Repeticao.NAO : repeticao;
        this.repetirAte = this.repeticao.repete() ? repetirAte : null;
        if (this.repeticao.repete()) concluido = false;
        this.titulo = titulo;
        this.data = data;
        this.dataFim = dataFim;
        this.hora = hora;
        this.local = local;
        this.observacao = observacao;
        this.alerta = alerta == null ? Alerta.NO_DIA : alerta;
    }

    public boolean mudaQuando(LocalDate data, LocalDate dataFim, LocalTime hora) {
        return !Objects.equals(this.data, data) || !Objects.equals(this.dataFim, dataFim) || !Objects.equals(this.hora, hora);
    }

    public void marcarConcluido(boolean concluido) {
        this.concluido = concluido;
    }

    public List<LocalDate> ocorrenciasEntre(LocalDate de, LocalDate ate) {
        if (repeticao.repete()) return repeticao.ocorrencias(data, repetirAte, de, ate);
        LocalDate fim = dataFim == null ? data : dataFim;
        return data.isAfter(ate) || fim.isBefore(de) ? List.of() : List.of(data);
    }

    public boolean ehDe(Long pessoaId) {
        return this.pessoaId.equals(pessoaId);
    }
}

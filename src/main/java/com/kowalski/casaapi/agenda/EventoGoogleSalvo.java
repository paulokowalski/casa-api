package com.kowalski.casaapi.agenda;

import jakarta.persistence.*;
import lombok.Getter;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Getter
@Table(name = "google_evento")
public class EventoGoogleSalvo {

    @Embeddable
    public record Id(@Column(name = "pessoa_id", nullable = false) Long pessoaId,
                     @Column(name = "calendario_id", nullable = false, length = 300) String calendarioId,
                     @Column(name = "evento_id", nullable = false, length = 300) String eventoId) implements Serializable {
    }

    @EmbeddedId
    private Id id;

    @Column(length = 200)
    private String calendario;

    @Column(nullable = false, length = 300)
    private String titulo;

    @Column(nullable = false)
    private LocalDate data;

    private LocalTime hora;

    @Column(name = "data_fim")
    private LocalDate dataFim;

    @Column(length = 300)
    private String local;

    @Column(length = 600)
    private String link;

    @Column(nullable = false)
    private boolean feriado;

    protected EventoGoogleSalvo() {
    }

    public EventoGoogleSalvo(Id id, String calendario, String titulo, LocalDate data, LocalTime hora, LocalDate dataFim,
                             String local, String link, boolean feriado) {
        this.id = id;
        this.calendario = corta(calendario, 200);
        this.titulo = corta(titulo, 300);
        this.data = data;
        this.hora = hora;
        this.dataFim = dataFim;
        this.local = corta(local, 300);
        this.link = link != null && link.length() <= 600 ? link : null;
        this.feriado = feriado;
    }

    private static String corta(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}

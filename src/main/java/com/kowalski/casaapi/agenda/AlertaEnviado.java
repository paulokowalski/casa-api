package com.kowalski.casaapi.agenda;

import jakarta.persistence.*;
import lombok.Getter;

import java.io.Serializable;
import java.time.Instant;

@Entity
@Getter
@Table(name = "agenda_alerta_enviado")
public class AlertaEnviado {

    @Embeddable
    public record Id(@Column(name = "pessoa_id", nullable = false) Long pessoaId,
                     @Column(nullable = false, length = 200) String chave) implements Serializable {
    }

    @EmbeddedId
    private Id id;

    @Column(name = "enviado_em", nullable = false)
    private Instant enviadoEm;

    protected AlertaEnviado() {
    }

    public AlertaEnviado(Id id, Instant enviadoEm) {
        this.id = id;
        this.enviadoEm = enviadoEm;
    }
}

package com.kowalski.casaapi.agenda;

import jakarta.persistence.*;
import lombok.Getter;

import java.io.Serializable;
import java.time.LocalDate;

@Entity
@Getter
@Table(name = "google_item_enviado")
public class ItemEnviadoGoogle {

    @Embeddable
    public record Id(@Column(name = "pessoa_id", nullable = false) Long pessoaId,
                     @Column(nullable = false, length = 200) String chave) implements Serializable {
    }

    @EmbeddedId
    private Id id;

    @Column(name = "evento_id", nullable = false, length = 300)
    private String eventoId;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false, length = 64)
    private String hash;

    protected ItemEnviadoGoogle() {
    }

    public ItemEnviadoGoogle(Id id, String eventoId, LocalDate data, String hash) {
        this.id = id;
        this.eventoId = eventoId;
        this.data = data;
        this.hash = hash;
    }
}

package com.kowalski.casaapi.crescimento.consulta;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "crescimento", name = "consulta_marcada")
public class ConsultaMarcada {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false)
    private LocalDate data;

    private LocalTime hora;

    @Column(length = 80)
    private String profissional;

    private UUID origemId;

    private UUID registroId;

    private Long criadoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static ConsultaMarcada nova(UUID criancaId, UUID origemId, Long criadoPor, Instant agora) {
        ConsultaMarcada m = new ConsultaMarcada();
        m.criancaId = criancaId;
        m.origemId = origemId;
        m.criadoPor = criadoPor;
        m.criadoEm = agora;
        return m;
    }

    public void marcarPara(LocalDate data, LocalTime hora, String profissional, Instant agora) {
        this.data = data;
        this.hora = hora;
        this.profissional = profissional;
        atualizadoEm = agora;
    }

    public void realizadaEm(UUID registroId, Instant agora) {
        this.registroId = registroId;
        atualizadoEm = agora;
    }

    public void reabrir(Instant agora) {
        registroId = null;
        atualizadoEm = agora;
    }

    public boolean aberta() {
        return registroId == null;
    }

    public boolean ehRetorno() {
        return origemId != null;
    }
}

package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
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
@Table(schema = "crescimento", name = "medicao")
public class Medicao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID criancaId;

    @Column(nullable = false)
    private LocalDate data;

    private Double pesoKg;

    private Double comprimentoCm;

    private Double perimetroCm;

    @Column(length = 1000)
    private String observacao;

    private Long criadoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static Medicao nova(UUID criancaId, Long criadoPor, Instant agora) {
        Medicao m = new Medicao();
        m.criancaId = criancaId;
        m.criadoPor = criadoPor;
        m.criadoEm = agora;
        m.atualizadoEm = agora;
        return m;
    }

    public void registrar(LocalDate data, Double pesoKg, Double comprimentoCm, Double perimetroCm, String observacao,
                          Instant agora) {
        if (pesoKg == null && comprimentoCm == null && perimetroCm == null)
            throw new RegraDeNegocioException("Informe pelo menos uma medida");
        this.data = data;
        this.pesoKg = pesoKg;
        this.comprimentoCm = comprimentoCm;
        this.perimetroCm = perimetroCm;
        this.observacao = observacao == null || observacao.isEmpty() ? null : observacao;
        this.atualizadoEm = agora;
    }
}

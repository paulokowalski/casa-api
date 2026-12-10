package com.kowalski.casaapi.compra;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Builder
@Getter
@Table
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TipoLancamento {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String nome;

    @Column(name = "dia_vencimento")
    private Integer diaVencimento;

    public static TipoLancamento novo(String nome, Integer diaVencimento) {
        TipoLancamento cartao = new TipoLancamento();
        cartao.alterar(nome, diaVencimento);
        return cartao;
    }

    public void alterar(String nome, Integer diaVencimento) {
        this.nome = nome;
        this.diaVencimento = diaVencimento;
    }
}

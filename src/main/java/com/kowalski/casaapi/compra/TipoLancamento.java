package com.kowalski.casaapi.compra;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.YearMonth;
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

    @Column(name = "dia_fechamento")
    private Integer diaFechamento;

    @Column(name = "dia_vencimento")
    private Integer diaVencimento;

    public static TipoLancamento novo(String nome, Integer diaFechamento, Integer diaVencimento) {
        TipoLancamento cartao = new TipoLancamento();
        cartao.alterar(nome, diaFechamento, diaVencimento);
        return cartao;
    }

    public void alterar(String nome, Integer diaFechamento, Integer diaVencimento) {
        this.nome = nome;
        this.diaFechamento = diaFechamento;
        this.diaVencimento = diaVencimento;
    }

    public YearMonth primeiraFaturaDe(LocalDate dataCompra) {
        return PrimeiraFatura.calcular(dataCompra, diaFechamento, diaVencimento);
    }
}

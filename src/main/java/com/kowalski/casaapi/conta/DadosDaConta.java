package com.kowalski.casaapi.conta;

import com.kowalski.casaapi.comum.Regra;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DadosDaConta(String descricao, TipoConta tipo, BigDecimal valor, Integer diaVencimento, LocalDate inicio,
                           LocalDate fim, Integer parcelaInicial, Integer totalParcelas, BigDecimal jurosMes,
                           boolean valorVariavel, boolean debitoAutomatico) {

    void exigirValidos() {
        Regra.exigirTexto(descricao(), "A descrição é obrigatória");
        Regra.exigir(descricao().trim().length() <= Conta.TAMANHO_MAXIMO_DESCRICAO,
                "A descrição deve ter até " + Conta.TAMANHO_MAXIMO_DESCRICAO + " caracteres");
        Regra.exigirInformado(tipo(), "O tipo é obrigatório (RECORRENTE, PARCELADA ou UNICA)");
        Regra.exigir(valor() != null && valor().signum() > 0, Conta.VALOR_MAIOR_QUE_ZERO);
        Regra.exigir(diaVencimento() != null && diaVencimento() >= 1 && diaVencimento() <= 31,
                "O dia do vencimento deve estar entre 1 e 31");
        Regra.exigir(jurosMes() == null || jurosMes().signum() >= 0, "Os juros não podem ser negativos");
        Regra.exigirInformado(inicio(), "O primeiro mês é obrigatório");
    }
}

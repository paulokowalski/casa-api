package com.kowalski.casaapi.pessoa;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

@Schema(description = "Dados da pessoa")
public record PessoaInput(
        @NotBlank(message = "O nome é obrigatório")
        @Schema(description = "Nome, único; é por ele que as compras indicam a pessoa (nomePessoaCompra)", example = "PAULO") String nome,
        @NotBlank(message = "O e-mail é obrigatório")
        @Schema(description = "E-mail de login (único)", example = "paulo@exemplo.com") String email,
        @Schema(description = "Senha de acesso (de 8 a 72 caracteres); vazia mantém a atual") String senha,
        @Schema(description = "ADMIN ou USUARIO; nulo mantém o atual (novo = USUARIO)", example = "USUARIO") Papel papel,
        @Schema(description = "Pode entrar no sistema; nulo mantém o atual (novo = true)", example = "true") Boolean ativo,
        @Schema(description = "Renda líquida mensal, base da renda na Gestão financeira; nulo mantém a atual, zero remove", example = "8500.00") BigDecimal renda,
        @Schema(description = "Orçamento mensal do cartão, base do orçamento na Gestão de Cartão; nulo mantém o atual, zero remove", example = "3000.00") BigDecimal orcamentoCartao) {
}

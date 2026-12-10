package com.kowalski.casaapi.pessoa;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Pessoa da casa")
public record PessoaResponse(
        @Schema(description = "Id", example = "1") Long id,
        @Schema(description = "Nome", example = "PAULO") String nome,
        @Schema(description = "E-mail de login; só vem para ADMIN e para a própria pessoa", example = "paulo@exemplo.com") String email,
        @Schema(description = "ADMIN ou USUARIO; só vem para ADMIN e para a própria pessoa", example = "USUARIO") Papel papel,
        @Schema(description = "Pode entrar no sistema; só vem para ADMIN e para a própria pessoa", example = "true") Boolean ativo,
        @Schema(description = "Tem senha cadastrada (pode fazer login); só vem para ADMIN e para a própria pessoa", example = "true") Boolean temAcesso,
        @Schema(description = "Renda líquida mensal do cadastro; só vem para ADMIN e para a própria pessoa", example = "8500.00") BigDecimal renda,
        @Schema(description = "Orçamento mensal do cartão do cadastro; só vem para ADMIN e para a própria pessoa", example = "3000.00") BigDecimal orcamentoCartao) {

    public static PessoaResponse de(Pessoa pessoa) {
        return new PessoaResponse(pessoa.getId(), pessoa.getNome(), pessoa.getEmail(), pessoa.getPapel(),
                pessoa.isAtivo(), pessoa.isTemAcesso(), pessoa.getRenda(), pessoa.getOrcamentoCartao());
    }

    public static PessoaResponse soIdENome(Pessoa pessoa) {
        return new PessoaResponse(pessoa.getId(), pessoa.getNome(), null, null, null, null, null, null);
    }
}

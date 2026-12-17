package com.kowalski.casaapi.conta;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

import static com.kowalski.casaapi.comum.Competencias.parseOuNulo;
import static com.kowalski.casaapi.comum.Competencias.parse;

@Schema(description = "Dados para cadastrar ou editar uma conta")
public record ContaInput(
        @NotNull(message = "A pessoa é obrigatória")
        @Schema(description = "Id da pessoa dona da conta", example = "1") Long pessoaId,
        @Schema(description = "Id da categoria (opcional)") UUID categoriaId,
        @NotBlank(message = "A descrição é obrigatória")
        @Size(max = Conta.TAMANHO_MAXIMO_DESCRICAO, message = "A descrição deve ter até {max} caracteres")
        @Schema(description = "Descrição (até 120 caracteres)", example = "Internet") String descricao,
        @NotNull(message = "O tipo é obrigatório (RECORRENTE, PARCELADA ou UNICA)")
        @Schema(description = "RECORRENTE (todo mês, com ou sem fim), PARCELADA (número fixo de parcelas) ou UNICA (um mês só)", example = "RECORRENTE") TipoConta tipo,
        @NotNull(message = Conta.VALOR_MAIOR_QUE_ZERO) @Positive(message = Conta.VALOR_MAIOR_QUE_ZERO)
        @Schema(description = "Valor mensal (maior que zero); em conta de valor variável, é a estimativa", example = "129.90") BigDecimal valor,
        @NotNull(message = DIA_INVALIDO) @Min(value = 1, message = DIA_INVALIDO) @Max(value = 31, message = DIA_INVALIDO)
        @Schema(description = "Dia do vencimento (1 a 31; em meses mais curtos, vira o último dia)", example = "10") Integer diaVencimento,
        @NotBlank(message = "O campo competenciaInicio é obrigatório (formato aaaa-mm)")
        @Schema(description = "Primeiro mês da conta (aaaa-mm)", example = "2026-01") String competenciaInicio,
        @Schema(description = "Último mês (aaaa-mm), só para RECORRENTE; vazio = sem fim") String competenciaFim,
        @Schema(description = "PARCELADA: número da parcela no primeiro mês (padrão 1), para cadastrar parcelamentos já em andamento", example = "1") Integer parcelaInicial,
        @Schema(description = "PARCELADA: total de parcelas", example = "12") Integer totalParcelas,
        @PositiveOrZero(message = "Os juros não podem ser negativos")
        @Schema(description = "PARCELADA: juros ao mês em %, opcional (usado para calcular a economia ao antecipar parcelas)", example = "1.99") BigDecimal jurosMes,
        @Schema(description = "O valor muda todo mês (ex.: luz); o valor informado é só a estimativa", example = "false") Boolean valorVariavel,
        @Schema(description = "Pago em débito automático: lançamentos vencidos são baixados sozinhos", example = "false") Boolean debitoAutomatico) {

    private static final String DIA_INVALIDO = "O dia do vencimento deve estar entre 1 e 31";

    public ContaInput {
        if (descricao != null) descricao = descricao.strip();
    }

    public DadosDaConta paraDados() {
        return new DadosDaConta(descricao, tipo, valor, diaVencimento, parse(competenciaInicio, "competenciaInicio"),
                tipo == TipoConta.RECORRENTE ? parseOuNulo(competenciaFim, "competenciaFim") : null,
                parcelaInicial, totalParcelas, jurosMes, Boolean.TRUE.equals(valorVariavel), Boolean.TRUE.equals(debitoAutomatico));
    }
}

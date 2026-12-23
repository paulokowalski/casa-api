package com.kowalski.casaapi.veiculo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class CuidadoDtos {

    static final int KM_MAXIMO = 2_000_000;
    static final String KM_ALTO_DEMAIS = "A quilometragem pode ir até 2.000.000";
    private static final String FEITO_NO_FUTURO = "A data em que foi feito não pode ser depois de hoje";
    private static final String VALOR_NEGATIVO = "O valor não pode ser negativo";
    private static final String VALOR_INVALIDO = "Valor inválido (ex.: 1250.00)";

    private CuidadoDtos() {
    }

    @Schema(description = "Cuidado do carro que vence por data; a revisão pode vencer também por quilometragem")
    public record CuidadoInput(
            @Schema(example = "IPVA") @NotNull(message = "Escolha o tipo do cuidado") TipoDeCuidado tipo,
            @Schema(description = "Nome livre; obrigatório em OUTRO", example = "Troca de óleo")
            @Size(max = 60, message = "O nome pode ter até {max} letras") String nome,
            @Schema(example = "2027-01-10") LocalDate proximaData,
            @Schema(description = "Só em REVISAO", example = "50000")
            @Positive(message = "A próxima quilometragem precisa ser maior que zero")
            @Max(value = KM_MAXIMO, message = KM_ALTO_DEMAIS) Integer proximaKm) {
    }

    @Schema(description = "Quando o cuidado foi feito, quanto custou e quando vence de novo; sem próxima data nem quilometragem = sem próxima vez")
    public record ConclusaoInput(
            @Schema(example = "2028-01-10") LocalDate proximaData,
            @Schema(description = "Só em REVISAO", example = "60000")
            @Positive(message = "A próxima quilometragem precisa ser maior que zero")
            @Max(value = KM_MAXIMO, message = KM_ALTO_DEMAIS) Integer proximaKm,
            @Schema(description = "Vazio = hoje", example = "2027-01-08")
            @PastOrPresent(message = FEITO_NO_FUTURO) LocalDate feitoEm,
            @Schema(description = "Quanto custou (R$); opcional", example = "1250.00")
            @PositiveOrZero(message = VALOR_NEGATIVO)
            @Digits(integer = 8, fraction = 2, message = VALOR_INVALIDO) BigDecimal valor) {

        FeitoInput feito(LocalDate hoje) {
            return new FeitoInput(feitoEm == null ? hoje : feitoEm, valor);
        }
    }

    @Schema(description = "Uma vez em que o cuidado foi feito")
    public record FeitoInput(
            @Schema(example = "2026-08-05")
            @NotNull(message = "Informe quando foi feito")
            @PastOrPresent(message = FEITO_NO_FUTURO) LocalDate data,
            @Schema(description = "Quanto custou (R$); opcional", example = "1250.00")
            @PositiveOrZero(message = VALOR_NEGATIVO)
            @Digits(integer = 8, fraction = 2, message = VALOR_INVALIDO) BigDecimal valor) {
    }

    @Schema(description = "Quilometragem do carro hoje")
    public record QuilometragemInput(
            @Schema(example = "45000")
            @NotNull(message = "Informe a quilometragem")
            @PositiveOrZero(message = "A quilometragem não pode ser negativa")
            @Max(value = KM_MAXIMO, message = KM_ALTO_DEMAIS) Integer km) {
    }

    @Schema(description = "Última quilometragem registrada")
    public record QuilometragemResponse(
            UUID id, int km,
            @Schema(description = "Dia do registro; vazio = data não informada") LocalDate data,
            @Schema(description = "Média por mês; vazio sem dois registros com 30 dias ou mais entre eles") Integer kmPorMes) {
    }

    @Schema(description = "Uma vez em que o cuidado foi feito")
    public record FeitoResponse(
            UUID id, LocalDate data,
            @Schema(description = "Quanto custou (R$); vazio = não informado") BigDecimal valor) {

        static FeitoResponse de(CuidadoFeito feito) {
            return new FeitoResponse(feito.getId(), feito.getData(), feito.getValor());
        }
    }

    @Schema(description = "Cuidado do carro e a situação dele hoje")
    public record CuidadoResponse(
            UUID id, TipoDeCuidado tipo, String nome,
            @Schema(description = "Nome livre ou o nome do tipo", example = "IPVA") String titulo,
            LocalDate proximaData, Integer proximaKm,
            @Schema(description = "Quando o carro deve chegar à próxima quilometragem, pela média") LocalDate previsaoPorKm,
            @Schema(description = "Última vez em que foi feito") LocalDate feitoEm,
            SituacaoDoCuidado situacao,
            @Schema(description = "Todas as vezes em que foi feito, a mais recente primeiro") List<FeitoResponse> feitos) {
    }

    record Acompanhamento(QuilometragemResponse quilometragem, List<CuidadoResponse> cuidados) {
    }

    public record CuidadoDoCarro(UUID id, String carro, String titulo, LocalDate proximaData, Integer proximaKm,
                                 SituacaoDoCuidado porQuilometragem) {
    }
}

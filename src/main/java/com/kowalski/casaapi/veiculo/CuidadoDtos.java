package com.kowalski.casaapi.veiculo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class CuidadoDtos {

    static final int KM_MAXIMO = 2_000_000;
    static final String KM_ALTO_DEMAIS = "A quilometragem pode ir até 2.000.000";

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

    @Schema(description = "Quando o cuidado vence de novo; tudo vazio = sem próxima vez")
    public record ProximaVezInput(
            @Schema(example = "2028-01-10") LocalDate proximaData,
            @Schema(description = "Só em REVISAO", example = "60000")
            @Positive(message = "A próxima quilometragem precisa ser maior que zero")
            @Max(value = KM_MAXIMO, message = KM_ALTO_DEMAIS) Integer proximaKm) {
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

    @Schema(description = "Cuidado do carro e a situação dele hoje")
    public record CuidadoResponse(
            UUID id, TipoDeCuidado tipo, String nome,
            @Schema(description = "Nome livre ou o nome do tipo", example = "IPVA") String titulo,
            LocalDate proximaData, Integer proximaKm,
            @Schema(description = "Quando o carro deve chegar à próxima quilometragem, pela média") LocalDate previsaoPorKm,
            @Schema(description = "Última vez em que foi feito") LocalDate feitoEm,
            SituacaoDoCuidado situacao) {
    }

    record Acompanhamento(QuilometragemResponse quilometragem, List<CuidadoResponse> cuidados) {
    }

    public record CuidadoDoCarro(UUID id, String carro, String titulo, LocalDate proximaData, Integer proximaKm,
                                 SituacaoDoCuidado porQuilometragem) {
    }
}

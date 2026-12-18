package com.kowalski.casaapi.passagens;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Rota monitorada pelo robô de passagens. Informe `datas` (datas fixas) OU `janela` (período flexível).")
public record RotaPassagemInput(
        @Schema(description = "Nome único da rota", example = "Fortaleza - São Paulo (set/2027)")
        @NotBlank(message = NOME) @Size(max = 80, message = NOME) String nome,
        @Schema(description = "false = pausada (o robô não busca, o histórico fica)", example = "true") Boolean ativa,
        @Schema(description = "Aeroportos de origem (código IATA)", example = "[\"FOR\"]") List<String> origem,
        @Schema(description = "Aeroportos de destino (código IATA)", example = "[\"GRU\", \"CGH\"]") List<String> destino,
        @Schema(description = "Datas fixas; volta vazia = só ida")
        @Size(max = 20, message = "No máximo {max} datas") List<@NotNull(message = IDA) @Valid Data> datas,
        @Schema(description = "Período flexível (no lugar das datas fixas)") @Valid Janela janela,
        @Schema(description = "Alerta quando o preço ficar igual ou abaixo disto (R$)", example = "1000")
        @Min(value = 1, message = PRECO_ALVO) @Max(value = 1_000_000, message = PRECO_ALVO) Integer precoAlvo,
        @Schema(description = "Máximo de escalas (vazio = qualquer)", example = "1")
        @Min(value = 0, message = ESCALAS) @Max(value = 3, message = ESCALAS) Integer maxEscalas,
        @Schema(description = "Alerta quando o preço ficar X% abaixo da média dos últimos 30 dias", example = "25")
        @Min(value = 1, message = QUEDA) @Max(value = 90, message = QUEDA) Integer quedaPct,
        @Schema(description = "Adultos", example = "1")
        @Min(value = 1, message = ADULTOS) @Max(value = 9, message = ADULTOS) Integer adultos,
        @Schema(description = "Crianças de 2 a 11 anos", example = "0")
        @Min(value = 0, message = CRIANCAS) @Max(value = 8, message = CRIANCAS) Integer criancas,
        @Schema(description = "Bebês (até 2 anos) com assento próprio", example = "0")
        @Min(value = 0, message = BEBES_ASSENTO) @Max(value = 8, message = BEBES_ASSENTO) Integer bebesAssento,
        @Schema(description = "Bebês (até 2 anos) no colo; no máximo um por adulto", example = "0")
        @Min(value = 0, message = BEBES_COLO) @Max(value = 8, message = BEBES_COLO) Integer bebesColo) {

    static final String NOME = "Informe um nome de até 80 letras";
    static final String IDA = "Informe a data de ida";
    static final String PERIODO = "Informe o início e o fim do período";
    static final String PRECO_ALVO = "Preço-alvo deve ficar entre 1 e 1000000";
    static final String ESCALAS = "Máximo de escalas deve ficar entre 0 e 3";
    static final String QUEDA = "Queda para alerta (%) deve ficar entre 1 e 90";
    static final String ADULTOS = "Adultos deve ficar entre 1 e 9";
    static final String CRIANCAS = "Crianças deve ficar entre 0 e 8";
    static final String BEBES_ASSENTO = "Bebês com assento deve ficar entre 0 e 8";
    static final String BEBES_COLO = "Bebês no colo deve ficar entre 0 e 8";
    static final String PASSO = "Intervalo entre idas deve ficar entre 1 e 30";
    static final String DIA_DA_SEMANA = "Dia da semana deve ficar entre 0 e 6";

    public RotaPassagemInput {
        nome = nome == null ? null : nome.trim().replaceAll("\\s+", " ");
    }

    public record Data(@JsonFormat(pattern = "yyyy-MM-dd")
                       @NotNull(message = IDA) @Future(message = "A ida precisa ser depois de hoje") LocalDate ida,
                       @JsonFormat(pattern = "yyyy-MM-dd") LocalDate volta) { }

    @Schema(description = "Testa uma ida a cada `passoDias` entre `inicio` e `fim`; com `duracao` [mín, máx] em dias, é ida e volta")
    public record Janela(@JsonFormat(pattern = "yyyy-MM-dd") @NotNull(message = PERIODO) LocalDate inicio,
                         @JsonFormat(pattern = "yyyy-MM-dd") @NotNull(message = PERIODO)
                         @Future(message = "O período precisa terminar depois de hoje") LocalDate fim,
                         @Min(value = 1, message = PASSO) @Max(value = 30, message = PASSO) Integer passoDias,
                         List<Integer> duracao,
                         @Schema(description = "Só estes dias da semana (0 = segunda ... 6 = domingo)")
                         List<@NotNull(message = "Dia da semana inválido (use de 0 = segunda a 6 = domingo)")
                         @Min(value = 0, message = DIA_DA_SEMANA) @Max(value = 6, message = DIA_DA_SEMANA) Integer> diasSemana) { }
}

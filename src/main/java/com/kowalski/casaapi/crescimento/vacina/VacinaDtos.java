package com.kowalski.casaapi.crescimento.vacina;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public final class VacinaDtos {

    private VacinaDtos() {
    }

    @Schema(description = "Dose aplicada")
    public record VacinaInput(@PastOrPresent(message = NO_FUTURO) @Schema(description = "Padrão: hoje") LocalDate aplicadaEm,
                              @Size(max = 40, message = LOTE_LONGO) String lote,
                              @Size(max = 80, message = LOCAL_LONGO) @Schema(description = "Unidade de saúde ou clínica") String local) {

        public VacinaInput {
            lote = semEspacosEmVolta(lote);
            local = semEspacosEmVolta(local);
        }
    }

    @Schema(description = "Vacina fora do calendário do SUS (particular, campanha...)")
    public record VacinaExtraInput(@NotBlank(message = "Informe o nome da vacina")
                                   @Size(max = 80, message = "O nome da vacina pode ter até {max} caracteres")
                                   @Schema(example = "Meningocócica B") String nome,
                                   @PastOrPresent(message = NO_FUTURO) LocalDate aplicadaEm,
                                   @Size(max = 40, message = LOTE_LONGO) String lote,
                                   @Size(max = 80, message = LOCAL_LONGO) String local) {

        public VacinaExtraInput {
            nome = semEspacosEmVolta(nome);
            lote = semEspacosEmVolta(lote);
            local = semEspacosEmVolta(local);
        }
    }

    private static final String NO_FUTURO = "A data não pode ser no futuro";
    private static final String LOTE_LONGO = "O lote pode ter até 40 caracteres";
    private static final String LOCAL_LONGO = "O local pode ter até 80 caracteres";

    private static String semEspacosEmVolta(String texto) {
        return texto == null ? null : texto.strip();
    }

    public enum SituacaoVacina {
        @Schema(description = "aplicada") APLICADA,
        @Schema(description = "na idade de tomar (até 30 dias depois da data)") TOMAR_AGORA,
        @Schema(description = "passou mais de 30 dias da data") ATRASADA,
        @Schema(description = "nos próximos 30 dias") PROXIMA,
        @Schema(description = "mais adiante") FUTURA,
        @Schema(description = "passou da idade máxima da dose; converse com a unidade de saúde") PRAZO_ENCERRADO
    }

    public record DoseResponse(String id, String vacina, String dose, int idadeMeses,
                               @Schema(description = "Data recomendada: pela idade real e pelo intervalo desde a dose anterior") LocalDate dataPrevista,
                               @Schema(description = "Última data para aplicar, quando há limite") LocalDate dataLimite,
                               SituacaoVacina situacao, LocalDate aplicadaEm, String lote, String local,
                               @Schema(description = "De onde vem a data, quando não é só a idade", example = "60 dias depois da dose anterior")
                               String explicacao,
                               @Schema(description = "A dose anterior venceu sem registro: a data desta ainda não é conhecida")
                               boolean aguardaAnterior) {
    }

    @Schema(description = "Doses de uma idade (ex.: 2 meses)")
    public record GrupoResponse(int idadeMeses, String rotulo, LocalDate data, int aplicadas, int total, List<DoseResponse> doses) {
    }

    public record ExtraResponse(String id, String nome, LocalDate aplicadaEm, String lote, String local) {
    }

    @Schema(description = "Carteira de vacinação")
    public record VacinasResponse(String versaoCalendario, String aviso, int aplicadas, int total, int pendentes,
                                  @Schema(description = "Data da próxima dose ainda não aplicada (pode estar no passado, se atrasada)") LocalDate proximaData,
                                  List<GrupoResponse> grupos, List<ExtraResponse> extras) {
    }
}

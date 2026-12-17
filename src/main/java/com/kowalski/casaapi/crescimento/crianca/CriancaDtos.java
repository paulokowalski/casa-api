package com.kowalski.casaapi.crescimento.crianca;

import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public final class CriancaDtos {

    private CriancaDtos() {
    }

    @Schema(description = "Dados da criança")
    public record CriancaInput(@NotBlank(message = "Informe o nome da criança")
                               @Size(max = 60, message = "O nome pode ter até {max} caracteres")
                               @Schema(example = "Pedro") String nome,
                               @NotNull(message = "Informe a data de nascimento")
                               @PastOrPresent(message = "A data de nascimento não pode ser no futuro")
                               @Schema(example = "2026-04-15") LocalDate nascimento,
                               @NotNull(message = "Informe o sexo (as curvas da OMS são diferentes para meninos e meninas)")
                               @Schema(example = "M") Sexo sexo,
                               @DecimalMin(value = "22", message = IDADE_GESTACIONAL) @DecimalMax(value = "44", message = IDADE_GESTACIONAL)
                               @Schema(description = "Semanas de gestação ao nascer", example = "39") Double idadeGestacionalSemanas,
                               @DecimalMin(value = "0.3", message = PESO) @DecimalMax(value = "7", message = PESO)
                               @Schema(example = "3.25") Double pesoNascerKg,
                               @DecimalMin(value = "20", message = COMPRIMENTO) @DecimalMax(value = "65", message = COMPRIMENTO)
                               @Schema(example = "49.5") Double comprimentoNascerCm,
                               @DecimalMin(value = "18", message = PERIMETRO) @DecimalMax(value = "45", message = PERIMETRO)
                               @Schema(example = "34.5") Double perimetroNascerCm,
                               @Schema(description = "Foto de perfil (id de uma foto da criança); null tira a foto") UUID fotoId) {

        private static final String IDADE_GESTACIONAL = "A idade gestacional deve estar entre 22 e 44 semanas";
        private static final String PESO = "O peso ao nascer deve estar em kg, por exemplo 3,25";
        private static final String COMPRIMENTO = "O comprimento ao nascer deve estar em cm, por exemplo 49,5";
        private static final String PERIMETRO = "O perímetro cefálico ao nascer deve estar em cm, por exemplo 34,5";

        public CriancaInput {
            if (nome != null) nome = nome.strip();
        }
    }

    @Schema(description = "Criança com a idade calculada para hoje")
    public record CriancaResponse(UUID id, UUID familiaId, String nome, LocalDate nascimento, Sexo sexo,
                                  Double idadeGestacionalSemanas, Double pesoNascerKg, Double comprimentoNascerCm,
                                  Double perimetroNascerCm,
                                  @Schema(description = "Nasceu com menos de 37 semanas") boolean prematuro,
                                  @Schema(description = "Idade em dias") int idadeDias,
                                  @Schema(description = "Idade corrigida em dias (prematuros, até 2 anos); null se não se aplica") Integer idadeCorrigidaDias,
                                  @Schema(example = "7 meses e 3 dias") String idade,
                                  @Schema(description = "Foto de perfil") FotoResponse foto,
                                  @Schema(description = "O usuário logado pode alterar os dados") boolean podeEditar) {
    }
}

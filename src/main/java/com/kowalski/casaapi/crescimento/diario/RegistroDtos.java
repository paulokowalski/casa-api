package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import com.kowalski.casaapi.crescimento.medida.MedidaDtos.MedicaoResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.crescimento.medida.MedidaDtos.*;

public final class RegistroDtos {

    public static final String TEXTO_LONGO = "O texto pode ter até {max} caracteres";
    public static final String NOME_DO_MOMENTO_LONGO = "O nome do momento pode ter até {max} caracteres";

    private RegistroDtos() {
    }

    @Schema(description = "Registro do diário. Envie as fotos antes (POST .../fotos) e passe os ids em fotoIds.")
    public record RegistroInput(@Schema(example = "2026-11-16", requiredMode = Schema.RequiredMode.REQUIRED)
                                @NotNull(message = INFORME_A_DATA) @PastOrPresent(message = DATA_NO_FUTURO) LocalDate data,
                                @Schema(example = "MOMENTO", requiredMode = Schema.RequiredMode.REQUIRED)
                                @NotNull(message = "Informe o tipo do registro") TipoRegistro tipo,
                                @Schema(example = "Rolou sozinho pela primeira vez!") @Size(max = 3000, message = TEXTO_LONGO) String texto,
                                @Schema(description = "Só em CONSULTA", example = "Dra. Ana, UBS Centro")
                                @Size(max = 80, message = "O profissional ou local pode ter até {max} caracteres") String profissional,
                                @Schema(description = "Só em CONSULTA: retorno marcado") LocalDate proximaConsulta,
                                @Schema(description = "Lugar no álbum (ex.: mes-3, primeira-sorriso); null = só no diário") String albumChave,
                                @Schema(description = "Nome do momento especial (só para chaves especial-*)")
                                @Size(max = 50, message = NOME_DO_MOMENTO_LONGO) String albumTitulo,
                                @DecimalMin(value = "0.3", message = PESO) @DecimalMax(value = "80", message = PESO) Double pesoKg,
                                @DecimalMin(value = "20", message = COMPRIMENTO) @DecimalMax(value = "200", message = COMPRIMENTO)
                                Double comprimentoCm,
                                @DecimalMin(value = "18", message = PERIMETRO) @DecimalMax(value = "65", message = PERIMETRO)
                                Double perimetroCm,
                                @Schema(description = "Fotos do registro, na ordem. Na alteração, null mantém as atuais; fotos que saírem da lista são apagadas.")
                                List<UUID> fotoIds,
                                @Schema(description = "Só em CONSULTA: a consulta marcada que este registro realiza") UUID consultaMarcadaId) {

        public RegistroInput {
            texto = texto == null ? null : texto.strip();
            profissional = profissional == null ? null : profissional.strip();
            albumTitulo = albumTitulo == null ? null : albumTitulo.strip();
        }

        public RegistroInput(LocalDate data, TipoRegistro tipo, String texto, String profissional, LocalDate proximaConsulta,
                             String albumChave, String albumTitulo, Double pesoKg, Double comprimentoCm, Double perimetroCm,
                             List<UUID> fotoIds) {
            this(data, tipo, texto, profissional, proximaConsulta, albumChave, albumTitulo, pesoKg, comprimentoCm, perimetroCm,
                    fotoIds, null);
        }
    }

    @Schema(description = "Lugar do álbum de um registro")
    public record AlbumRef(String chave, String titulo, @Schema(example = "Mêsversário · 3 meses") String rotulo) {
    }

    @Schema(description = "Registro do diário")
    public record RegistroResponse(UUID id, UUID criancaId, LocalDate data, int idadeDias, String idade,
                                   @Schema(description = "Mês de vida completo na data (0 = primeiro mês)") int mesDeVida,
                                   TipoRegistro tipo, String texto, String profissional, LocalDate proximaConsulta,
                                   AlbumRef album, MedicaoResponse medicao, List<FotoResponse> fotos,
                                   Long criadoPor, String criadoPorNome, Instant criadoEm, Instant atualizadoEm) {
    }

    @Schema(description = "Item da linha do tempo: um registro do diário ou uma medição avulsa")
    public record ItemLinhaDoTempo(@Schema(example = "REGISTRO") String origem, TipoRegistro tipo, LocalDate data,
                                   int idadeDias, String idade, int mesDeVida,
                                   RegistroResponse registro,
                                   @Schema(description = "Medição avulsa (origem MEDICAO)") MedicaoResponse medicao,
                                   @Schema(description = "Diferença de peso para a pesagem anterior, em gramas") Integer ganhoPesoGramas,
                                   Integer ganhoPesoDias) {
    }

    @Schema(description = "Página da linha do tempo, da mais recente para a mais antiga")
    public record LinhaDoTempoResponse(List<ItemLinhaDoTempo> itens, int pagina, int tamanho, int total, boolean temMais) {
    }
}

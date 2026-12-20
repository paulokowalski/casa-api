package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.diario.RegistroDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.UUID;

@Tag(name = "Crescimento: diário", description = "Momentos, consultas e pesagens com fotos, e a linha do tempo")
interface DiarioControllerDoc {

    String TAMANHO_DA_PAGINA = "O tamanho da página vai de 1 a 100";

    @Operation(summary = "Linha do tempo", description = "Registros do diário e medições avulsas, do mais recente ao mais antigo, "
            + "com fotos, idade e ganho de peso. Agrupe por mesDeVida para separar por mês.")
    LinhaDoTempoResponse linhaDoTempo(UUID criancaId,
                                      @Parameter(description = "Filtra por tipo (PESAGEM inclui as medições avulsas)") TipoRegistro tipo,
                                      @Parameter(description = "Só registros com foto") boolean soComFotos,
                                      @Min(value = 0, message = "A página começa em 0") int pagina,
                                      @Min(value = 1, message = TAMANHO_DA_PAGINA) @Max(value = 100, message = TAMANHO_DA_PAGINA) int tamanho);

    @Operation(summary = "Novo registro", description = "Medidas informadas viram também uma medição (com percentil). Só responsáveis.")
    RegistroResponse criar(UUID criancaId, @Valid RegistroInput dados);

    @Operation(summary = "Registro do diário")
    RegistroResponse buscar(UUID criancaId, UUID id);

    @Operation(summary = "Alterar registro", description = "Só responsáveis. fotoIds null mantém as fotos; fotos tiradas da lista são apagadas.")
    RegistroResponse atualizar(UUID criancaId, UUID id, @Valid RegistroInput dados);

    @Operation(summary = "Retorno realizado", description = "Marca como realizada a consulta de retorno desta data: ela sai da agenda "
            + "e do resumo (proximaConsulta). Alterar a data do retorno no registro desfaz a marca. Só responsáveis.")
    void marcarRetornoRealizado(UUID criancaId, LocalDate data);

    @Operation(summary = "Excluir registro", description = "Apaga também as fotos e as medidas do registro. Só responsáveis.")
    void excluir(UUID criancaId, UUID id);
}

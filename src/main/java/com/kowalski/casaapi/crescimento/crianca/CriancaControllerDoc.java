package com.kowalski.casaapi.crescimento.crianca;

import com.kowalski.casaapi.crescimento.crianca.CriancaDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

@Tag(name = "Crescimento: crianças", description = "Cadastro das crianças da família")
interface CriancaControllerDoc {

    @Operation(summary = "Crianças da família", description = "Em ordem de nascimento, com a idade de hoje.")
    List<CriancaResponse> listar(UUID familiaId);

    @Operation(summary = "Cadastrar criança", description = "Só responsáveis.")
    CriancaResponse criar(UUID familiaId, @Valid CriancaInput dados);

    @Operation(summary = "Dados da criança")
    CriancaResponse buscar(UUID id);

    @Operation(summary = "Alterar dados da criança", description = "Só responsáveis. Também define a foto de perfil (fotoId).")
    CriancaResponse atualizar(UUID id, @Valid CriancaInput dados);

    @Operation(summary = "Excluir criança", description = "Apaga também as medidas e as fotos (inclusive os arquivos). Só responsáveis.")
    void excluir(UUID id);
}

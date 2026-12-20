package com.kowalski.casaapi.crescimento.medida;

import com.kowalski.casaapi.crescimento.medida.MedidaDtos.*;
import com.kowalski.casaapi.crescimento.oms.Indicador;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

@Tag(name = "Crescimento: medidas", description = "Peso, comprimento e perímetro cefálico com os percentis da OMS")
interface MedicaoControllerDoc {

    @Operation(summary = "Medições", description = "Mais recentes primeiro, com escore-z, percentil e faixa da OMS.")
    List<MedicaoResponse> listar(UUID criancaId);

    @Operation(summary = "Registrar medição", description = "Só responsáveis.")
    MedicaoResponse criar(UUID criancaId, @Valid MedicaoInput dados);

    @Operation(summary = "Alterar medição", description = "Só responsáveis.")
    MedicaoResponse atualizar(UUID criancaId, UUID id, @Valid MedicaoInput dados);

    @Operation(summary = "Excluir medição", description = "Só responsáveis.")
    void excluir(UUID criancaId, UUID id);

    @Operation(summary = "Resumo do crescimento", description = "Últimas medidas com percentil, ganho de peso e alertas.")
    ResumoResponse resumo(UUID criancaId);

    @Operation(summary = "Curva de crescimento", description = "Linhas P3, P15, P50, P85 e P97 da OMS e as medidas da criança. "
            + "Para prematuros até 2 anos, os dias estão na idade corrigida.")
    CurvaResponse curva(UUID criancaId, Indicador indicador);
}

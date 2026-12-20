package com.kowalski.casaapi.crescimento.vacina;

import com.kowalski.casaapi.crescimento.vacina.VacinaDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;

@Tag(name = "Crescimento: vacinas", description = "Carteira de vacinação pelo calendário do SUS")
interface VacinaControllerDoc {

    @Operation(summary = "Carteira de vacinação", description = "Doses por idade com a situação (aplicada, tomar agora, atrasada, próxima...) e as extras.")
    VacinasResponse vacinas(UUID criancaId);

    @Operation(summary = "Registrar dose do calendário", description = "Ex.: penta2, bcg. Sem data, usa hoje. Só responsáveis.")
    DoseResponse aplicar(UUID criancaId, String vacinaId, @Valid VacinaInput dados);

    @Operation(summary = "Registrar vacina fora do calendário", description = "Só responsáveis.")
    ExtraResponse aplicarExtra(UUID criancaId, @Valid VacinaExtraInput dados);

    @Operation(summary = "Desfazer registro de vacina", description = "Só responsáveis.")
    void remover(UUID criancaId, String vacinaId);
}

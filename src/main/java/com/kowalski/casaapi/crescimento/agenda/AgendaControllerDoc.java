package com.kowalski.casaapi.crescimento.agenda;

import com.kowalski.casaapi.crescimento.agenda.AgendaService.Compromisso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;

@Tag(name = "Crescimento: agenda", description = "Próximas vacinas, consulta e mêsversário")
interface AgendaControllerDoc {

    @Operation(summary = "Agenda", description = "Vacinas atrasadas e dos próximos 60 dias (agrupadas por data), as consultas marcadas de hoje em diante e o próximo mêsversário.")
    List<Compromisso> agenda(UUID criancaId);
}

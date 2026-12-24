package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Agenda", description = "Agenda de cada usuário: compromissos marcados, contas, fatura e Crescimento, com alertas no Telegram")
interface MinhaAgendaControllerDoc {

    @Operation(summary = "Minha agenda", description = "Itens do período (até 400 dias) do usuário logado: compromissos marcados, "
            + "vencimentos das contas, faturas dos cartões (no dia de vencimento do cadastro do cartão) e consultas, vacinas e "
            + "mêsversários das crianças das famílias dele.")
    List<ItemAgenda> itens(LocalDate de, LocalDate ate);

    @Operation(summary = "Marcar compromisso")
    ItemAgenda criar(@Valid CompromissoInput dados);

    @Operation(summary = "Compromisso")
    ItemAgenda buscar(UUID id);

    @Operation(summary = "Alterar compromisso", description = "Mudar a data, a hora ou o alerta faz o alerta ser enviado de novo.")
    ItemAgenda atualizar(UUID id, @Valid CompromissoInput dados);

    @Operation(summary = "Marcar como feito")
    ItemAgenda concluir(UUID id);

    @Operation(summary = "Desfazer feito")
    ItemAgenda reabrir(UUID id);

    @Operation(summary = "Excluir compromisso")
    void excluir(UUID id);

    @Operation(summary = "Pular uma data do que se repete", description = "Tira só essa data da agenda, dos alertas e do Google; as "
            + "outras continuam. Mudar a primeira data ou a repetição traz de volta as datas puladas. Pular a última data que "
            + "resta exclui o compromisso. Data que não é da repetição: 400.")
    void pularData(UUID id, LocalDate data);

    @Operation(summary = "Minha configuração", description = "Chat do Telegram para os alertas.")
    ConfiguracaoAgenda configuracao();

    @Operation(summary = "Salvar configuração", description = "telegramChatId nulo ou vazio desliga os alertas.")
    ConfiguracaoAgenda salvarConfiguracao(ConfiguracaoInput dados);

    @Operation(summary = "Testar o Telegram", description = "Manda uma mensagem de teste para o chat configurado.")
    void testarTelegram();
}

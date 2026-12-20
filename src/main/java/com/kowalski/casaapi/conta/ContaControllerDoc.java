package com.kowalski.casaapi.conta;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

@Tag(name = "Contas", description = "Contas fixas (recorrentes, parceladas, únicas) e seus lançamentos mensais")
interface ContaControllerDoc {

    @Operation(summary = "Listar contas da pessoa",
            description = "Com parcela atual, parcelas restantes e saldo calculados para o mês corrente.")
    List<ContaResponse> listar(@Parameter(description = "Id da pessoa", example = "1") Long pessoaId);

    @Operation(summary = "Cadastrar conta")
    @ApiResponse(responseCode = "201", description = "Conta cadastrada")
    @ApiResponse(responseCode = "404", description = "Pessoa ou categoria não encontradas")
    ContaResponse criar(@Valid ContaInput input);

    @Operation(summary = "Editar conta",
            description = "Altera a conta e recalcula os lançamentos **não pagos** a partir de `aPartirDe` "
                    + "(padrão: mês atual). Lançamentos já pagos, os marcados à mão como pagos ou não pagos e, nas contas de valor variável, "
                    + "os com o valor real já informado não mudam.")
    @ApiResponse(responseCode = "200", description = "Conta editada")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada (ou de outra pessoa)")
    ContaResponse editar(@Parameter(description = "Id da conta") UUID id,
                         @Valid ContaInput input,
                         @Parameter(description = "Mês (aaaa-mm) a partir do qual a mudança vale", example = "2026-12") String aPartirDe);

    @Operation(summary = "Antecipar as últimas parcelas",
            description = "Conta parcelada: marca as últimas `parcelas` como pagas antes do vencimento. A conta passa a terminar "
                    + "antes e os lançamentos não pagos desses meses somem. Com `valorPago`, registra o pagamento como um gasto pago "
                    + "no mês de `dataPagamento`.")
    @ApiResponse(responseCode = "200", description = "Parcelas antecipadas")
    @ApiResponse(responseCode = "400", description = "Conta não parcelada ou quantidade fora do possível")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada (ou de outra pessoa)")
    ContaResponse antecipar(@Parameter(description = "Id da conta") UUID id, @Valid AntecipacaoInput input);

    @Operation(summary = "Extrato do financiamento",
            description = "Conta parcelada: todas as parcelas, da primeira à última do contrato, com a situação de cada uma "
                    + "(antes do cadastro, paga, atrasada, a vencer ou antecipada) e os totais. Só lê: não gera lançamentos.")
    @ApiResponse(responseCode = "200", description = "Extrato do financiamento")
    @ApiResponse(responseCode = "400", description = "A conta não é parcelada")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada (ou de outra pessoa)")
    ExtratoDoFinanciamento extrato(@Parameter(description = "Id da conta") UUID id);

    @Operation(summary = "Desfazer a antecipação",
            description = "As parcelas antecipadas voltam a ser cobradas nos meses delas. O gasto do pagamento, se foi registrado, "
                    + "continua: exclua-o à parte.")
    @ApiResponse(responseCode = "200", description = "Antecipação desfeita")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada (ou de outra pessoa)")
    ContaResponse desfazerAntecipacao(@Parameter(description = "Id da conta") UUID id);

    @Operation(summary = "Excluir conta",
            description = "Sem `aPartirDe` (ou com o mês de início), apaga a conta e o histórico. "
                    + "Com um mês posterior, encerra a conta no mês anterior e remove só os lançamentos não pagos dali em diante.")
    @ApiResponse(responseCode = "204", description = "Conta excluída ou encerrada")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada (ou de outra pessoa)")
    void excluir(@Parameter(description = "Id da conta") UUID id,
                 @Parameter(description = "Mês (aaaa-mm) a partir do qual a conta deixa de existir", example = "2027-01") String aPartirDe);

    @Operation(summary = "Lançamentos do período",
            description = "Um lançamento por conta e mês entre `de` e `ate` (inclusive, no máximo 36 meses). "
                    + "Os meses que ainda não existem são gerados na hora. Contas de valor variável sem valor informado "
                    + "vêm com `valorEstimado = true`. Contas em débito automático já vencidas são marcadas como pagas, "
                    + "a não ser que a baixa tenha sido alterada à mão.")
    List<LancamentoResponse> lancamentos(@Parameter(description = "Id da pessoa", example = "1") Long pessoaId,
                                         @Parameter(description = "Primeiro mês (aaaa-mm)", example = "2026-01") String de,
                                         @Parameter(description = "Último mês (aaaa-mm), inclusive", example = "2026-12") String ate);

    @Operation(summary = "Atualizar lançamento",
            description = "Marca como pago/não pago e/ou informa o valor real. Só os campos enviados mudam. "
                    + "Em conta de valor variável, o novo valor passa a ser a estimativa dos meses seguintes ainda estimados.")
    @ApiResponse(responseCode = "200", description = "Lançamento atualizado")
    @ApiResponse(responseCode = "404", description = "Lançamento não encontrado (ou de outra pessoa)")
    LancamentoResponse atualizarLancamento(@Parameter(description = "Id do lançamento") UUID id,
                                           @Valid LancamentoInput input);
}

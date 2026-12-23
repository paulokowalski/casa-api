package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.CuidadoDtos.ConclusaoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemInput;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.UUID;

@Tag(name = "Cuidados do carro", description = "IPVA, licenciamento, seguro, revisão e outros cuidados com vencimento, e a "
        + "quilometragem do carro. Saem junto do carro em GET /v1/veiculos. Só ADMIN.")
interface CuidadoControllerDoc {

    @Operation(summary = "Adicionar cuidado", description = "A próxima quilometragem só vale na revisão.")
    @ApiResponse(responseCode = "204", description = "Cuidado adicionado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Carro não encontrado")
    void adicionar(UUID id, @Valid CuidadoInput dados);

    @Operation(summary = "Alterar cuidado")
    @ApiResponse(responseCode = "204", description = "Cuidado alterado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Cuidado não encontrado nesse carro")
    void alterar(UUID id, UUID cuidadoId, @Valid CuidadoInput dados);

    @Operation(summary = "Marcar cuidado como feito", description = "Guarda quando foi feito (hoje, se não vier), o "
            + "valor opcional e quando vence de novo; sem "
            + "próxima data nem quilometragem, o cuidado para de avisar.")
    @ApiResponse(responseCode = "204", description = "Feito registrado")
    @ApiResponse(responseCode = "400", description = "Data, valor ou próxima vez inválidos")
    @ApiResponse(responseCode = "404", description = "Cuidado não encontrado nesse carro")
    void concluir(UUID id, UUID cuidadoId, @Valid ConclusaoInput conclusao);

    @Operation(summary = "Incluir no histórico", description = "Uma vez antiga em que o cuidado foi feito; não muda a próxima.")
    @ApiResponse(responseCode = "204", description = "Registro incluído")
    @ApiResponse(responseCode = "400", description = "Data ou valor inválidos")
    @ApiResponse(responseCode = "404", description = "Cuidado não encontrado nesse carro")
    void adicionarFeito(UUID id, UUID cuidadoId, @Valid FeitoInput dados);

    @Operation(summary = "Corrigir a data ou o valor de um registro do histórico")
    @ApiResponse(responseCode = "204", description = "Registro alterado")
    @ApiResponse(responseCode = "400", description = "Data ou valor inválidos")
    @ApiResponse(responseCode = "404", description = "Registro não encontrado nesse cuidado")
    void alterarFeito(UUID id, UUID cuidadoId, UUID feitoId, @Valid FeitoInput dados);

    @Operation(summary = "Apagar um registro do histórico")
    @ApiResponse(responseCode = "204", description = "Registro apagado")
    @ApiResponse(responseCode = "404", description = "Registro não encontrado nesse cuidado")
    void removerFeito(UUID id, UUID cuidadoId, UUID feitoId);

    @Operation(summary = "Excluir cuidado", description = "Apaga também o histórico dele.")
    @ApiResponse(responseCode = "204", description = "Cuidado excluído")
    @ApiResponse(responseCode = "404", description = "Cuidado não encontrado nesse carro")
    void remover(UUID id, UUID cuidadoId);

    @Operation(summary = "Registrar quilometragem", description = "Guarda a quilometragem com a data de hoje.")
    @ApiResponse(responseCode = "204", description = "Quilometragem registrada")
    @ApiResponse(responseCode = "400", description = "Menor que a última registrada ou inválida")
    @ApiResponse(responseCode = "404", description = "Carro não encontrado")
    void registrarQuilometragem(UUID id, @Valid QuilometragemInput dados);

    @Operation(summary = "Apagar a última quilometragem", description = "Para corrigir um engano; os registros anteriores ficam.")
    @ApiResponse(responseCode = "204", description = "Quilometragem apagada")
    @ApiResponse(responseCode = "400", description = "Não é o último registro")
    @ApiResponse(responseCode = "404", description = "Registro não encontrado nesse carro")
    void apagarQuilometragem(UUID id, UUID registroId);
}

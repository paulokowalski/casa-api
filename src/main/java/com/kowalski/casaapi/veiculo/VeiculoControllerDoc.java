package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.OpcaoFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoInput;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

@Tag(name = "Veículos", description = "Carros monitorados na tabela FIPE: cadastro, ficha técnica e histórico de valores. "
        + "Só ADMIN.")
interface VeiculoControllerDoc {

    @Operation(summary = "Carros monitorados", description = "Cada carro com os dados da FIPE, a ficha técnica, os "
            + "cuidados, a última quilometragem e o histórico mês a mês (a API registra o valor do mês todo dia às 7h10).")
    List<VeiculoResponse> listar();

    @Operation(summary = "Cadastrar carro", description = "Confere o código e o ano-modelo na tabela FIPE, guarda os dados "
            + "dela e já registra o valor do mês.")
    @ApiResponse(responseCode = "201", description = "Carro cadastrado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou carro já cadastrado")
    @ApiResponse(responseCode = "404", description = "Código ou ano-modelo não existe na tabela FIPE")
    @ApiResponse(responseCode = "503", description = "Tabela FIPE indisponível")
    VeiculoResponse criar(@Valid VeiculoInput dados);

    @Operation(summary = "Alterar carro", description = "Substitui o nome e a ficha técnica; se o código ou o ano-modelo "
            + "mudar, consulta a tabela FIPE de novo.")
    @ApiResponse(responseCode = "200", description = "Carro alterado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou carro já cadastrado")
    @ApiResponse(responseCode = "404", description = "Carro não encontrado ou fora da tabela FIPE")
    @ApiResponse(responseCode = "503", description = "Tabela FIPE indisponível")
    VeiculoResponse atualizar(UUID id, @Valid VeiculoInput dados);

    @Operation(summary = "Excluir carro", description = "Para de monitorar e apaga os cuidados e as quilometragens "
            + "do carro; o histórico de valores da FIPE fica guardado.")
    @ApiResponse(responseCode = "204", description = "Carro excluído")
    @ApiResponse(responseCode = "404", description = "Carro não encontrado")
    void remover(UUID id);

    @Operation(summary = "Marcas de carro da tabela FIPE")
    List<OpcaoFipe> marcas();

    @Operation(summary = "Modelos de uma marca na tabela FIPE")
    List<OpcaoFipe> modelos(String marca);

    @Operation(summary = "Anos-modelo de um modelo na tabela FIPE")
    List<OpcaoFipe> anos(String marca, String modelo);

    @Operation(summary = "Dados e valor FIPE de um modelo e ano", description = "Devolve o código FIPE usado no cadastro.")
    ConsultaFipe consultarModelo(String marca, String modelo, String ano);

    @Operation(summary = "Anos-modelo de um código FIPE")
    List<OpcaoFipe> anosDoCodigo(String codigo);

    @Operation(summary = "Dados e valor FIPE de um código e ano-modelo")
    ConsultaFipe consultar(String codigo, String ano);
}

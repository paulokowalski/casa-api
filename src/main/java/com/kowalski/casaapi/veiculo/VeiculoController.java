package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.OpcaoFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoInput;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/veiculos", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Veículos", description = "Carros monitorados na tabela FIPE: cadastro, ficha técnica e histórico de valores. "
        + "Ver: qualquer usuário; cadastrar, alterar, excluir e consultar a FIPE: só ADMIN.")
public class VeiculoController {

    private final VeiculoService service;

    @GetMapping
    @Operation(summary = "Carros monitorados", description = "Cada carro com os dados da FIPE, a ficha técnica e o "
            + "histórico mês a mês (a API registra o valor do mês todo dia às 7h10).")
    public List<VeiculoResponse> listar() {
        return service.listar();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastrar carro", description = "Confere o código e o ano-modelo na tabela FIPE, guarda os dados "
            + "dela e já registra o valor do mês.")
    @ApiResponse(responseCode = "201", description = "Carro cadastrado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou carro já cadastrado")
    @ApiResponse(responseCode = "404", description = "Código ou ano-modelo não existe na tabela FIPE")
    @ApiResponse(responseCode = "503", description = "Tabela FIPE indisponível")
    public VeiculoResponse criar(@Valid @RequestBody VeiculoInput dados) {
        return service.criar(dados);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Alterar carro", description = "Substitui o nome e a ficha técnica; se o código ou o ano-modelo "
            + "mudar, consulta a tabela FIPE de novo.")
    @ApiResponse(responseCode = "200", description = "Carro alterado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos ou carro já cadastrado")
    @ApiResponse(responseCode = "404", description = "Carro não encontrado ou fora da tabela FIPE")
    @ApiResponse(responseCode = "503", description = "Tabela FIPE indisponível")
    public VeiculoResponse atualizar(@PathVariable UUID id, @Valid @RequestBody VeiculoInput dados) {
        return service.atualizar(id, dados);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir carro", description = "Para de monitorar; o histórico de valores fica guardado.")
    @ApiResponse(responseCode = "204", description = "Carro excluído")
    @ApiResponse(responseCode = "404", description = "Carro não encontrado")
    public void remover(@PathVariable UUID id) {
        service.remover(id);
    }

    @GetMapping("/fipe/marcas")
    @Operation(summary = "Marcas de carro da tabela FIPE")
    public List<OpcaoFipe> marcas() {
        return service.marcas();
    }

    @GetMapping("/fipe/marcas/{marca}/modelos")
    @Operation(summary = "Modelos de uma marca na tabela FIPE")
    public List<OpcaoFipe> modelos(@PathVariable String marca) {
        return service.modelos(marca);
    }

    @GetMapping("/fipe/marcas/{marca}/modelos/{modelo}/anos")
    @Operation(summary = "Anos-modelo de um modelo na tabela FIPE")
    public List<OpcaoFipe> anos(@PathVariable String marca, @PathVariable String modelo) {
        return service.anos(marca, modelo);
    }

    @GetMapping("/fipe/marcas/{marca}/modelos/{modelo}/anos/{ano}")
    @Operation(summary = "Dados e valor FIPE de um modelo e ano", description = "Devolve o código FIPE usado no cadastro.")
    public ConsultaFipe consultarModelo(@PathVariable String marca, @PathVariable String modelo, @PathVariable String ano) {
        return service.consultarModelo(marca, modelo, ano);
    }

    @GetMapping("/fipe/codigos/{codigo}/anos")
    @Operation(summary = "Anos-modelo de um código FIPE")
    public List<OpcaoFipe> anosDoCodigo(@PathVariable String codigo) {
        return service.anosDoCodigo(codigo);
    }

    @GetMapping("/fipe/codigos/{codigo}/anos/{ano}")
    @Operation(summary = "Dados e valor FIPE de um código e ano-modelo")
    public ConsultaFipe consultar(@PathVariable String codigo, @PathVariable String ano) {
        return service.consultar(codigo, ano);
    }
}

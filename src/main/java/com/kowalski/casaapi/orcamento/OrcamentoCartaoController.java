package com.kowalski.casaapi.orcamento;

import com.kowalski.casaapi.pessoa.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import static com.kowalski.casaapi.comum.Competencias.de;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/orcamentos-cartao", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Orçamento do cartão", description = "Teto de gastos mensal no cartão, usado na Gestão de Cartão")
public class OrcamentoCartaoController {

    private final OrcamentoCartaoService orcamentoService;
    private final UsuarioLogado usuarioLogado;

    @GetMapping("/{ano}/{mes}")
    @Operation(summary = "Orçamento do cartão no mês",
            description = "Sem valor próprio no mês, vale o do último mês anterior que tiver (`herdado = true`); sem nenhum, "
                    + "vale o orçamento do cadastro da pessoa (`doCadastro = true`). Sem nada, `valor` vem nulo.")
    public OrcamentoCartaoResponse obter(@Parameter(description = "Ano", example = "2026") @PathVariable int ano,
                                         @Parameter(description = "Mês (1 a 12)", example = "11") @PathVariable int mes,
                                         @Parameter(description = "Id da pessoa", example = "1") @RequestParam Long pessoaId) {
        return orcamentoService.obter(usuarioLogado.pessoaId(pessoaId), de(ano, mes));
    }

    @PutMapping("/{ano}/{mes}")
    @Operation(summary = "Definir orçamento do cartão a partir do mês",
            description = "O valor vale para este mês e os seguintes, até outro mês ter valor próprio. Valor vazio ou zero "
                    + "volta a usar o orçamento do cadastro a partir do mês (ou fica sem orçamento, se o cadastro não tiver).")
    @ApiResponse(responseCode = "200", description = "Orçamento salvo")
    @ApiResponse(responseCode = "404", description = "Pessoa não encontrada")
    public OrcamentoCartaoResponse salvar(@Parameter(description = "Ano", example = "2026") @PathVariable int ano,
                                          @Parameter(description = "Mês (1 a 12)", example = "11") @PathVariable int mes,
                                          @Parameter(description = "Id da pessoa", example = "1") @RequestParam Long pessoaId,
                                          @RequestBody OrcamentoCartaoInput input) {
        return orcamentoService.salvar(usuarioLogado.pessoaId(pessoaId), de(ano, mes), input);
    }
}

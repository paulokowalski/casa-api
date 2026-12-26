package com.kowalski.casaapi.pessoa;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Pessoas", description = "Pessoas da casa e seus acessos. Criar, alterar e excluir é só para ADMIN.")
interface PessoaControllerDoc {

    @Operation(summary = "Listar pessoas", description = "Ordenadas por nome. A senha nunca é devolvida.")
    List<PessoaResponse> listar();

    @Operation(summary = "Cadastrar pessoa (ADMIN)",
            description = "Nome e e-mail são obrigatórios e o e-mail não pode repetir. "
                    + "Com `senha` (de 8 a 72 caracteres), a pessoa passa a poder entrar.")
    @ApiResponse(responseCode = "201", description = "Pessoa cadastrada")
    PessoaResponse criar(@Valid PessoaInput input);

    @Operation(summary = "Alterar pessoa (ADMIN)",
            description = "`senha` vazia mantém a atual; `papel` e `ativo` nulos não mudam. "
                    + "Senha nova encerra as sessões da pessoa. O admin não pode tirar o próprio papel de admin, "
                    + "se desativar nem mudar por aqui a própria senha (ver /v1/auth/senha).")
    @ApiResponse(responseCode = "200", description = "Pessoa alterada")
    @ApiResponse(responseCode = "404", description = "Pessoa não encontrada")
    PessoaResponse atualizar(@Parameter(description = "Id da pessoa", example = "1") Long id, @Valid PessoaInput input);

    @Operation(summary = "Excluir pessoa (ADMIN)", description = "Não é possível excluir a si mesmo.")
    @ApiResponse(responseCode = "204", description = "Pessoa excluída")
    @ApiResponse(responseCode = "404", description = "Pessoa não encontrada")
    void excluir(@Parameter(description = "Id da pessoa", example = "1") Long id);
}

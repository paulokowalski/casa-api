package com.kowalski.casaapi.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@Tag(name = "Autenticação", description = "Login e dados do usuário logado")
interface AuthControllerDoc {

    @SecurityRequirements
    @Operation(summary = "Entrar com e-mail e senha",
            description = "Devolve o token JWT (válido por 8 horas por padrão) e os dados do usuário. "
                    + "Após 5 senhas erradas seguidas, o e-mail fica bloqueado por 15 minutos (senha nova definida pelo admin "
                    + "libera na hora), e após 20 senhas erradas "
                    + "vindas do mesmo endereço, esse endereço fica bloqueado por 15 minutos.")
    @ApiResponse(responseCode = "200", description = "Login feito")
    @ApiResponse(responseCode = "401", description = "E-mail ou senha incorretos, ou pessoa sem acesso/inativa")
    @ApiResponse(responseCode = "429", description = "Muitas tentativas erradas; a mensagem diz quantos minutos faltam")
    LoginResponse login(@Valid LoginInput input, HttpServletRequest requisicao);

    @Operation(summary = "Trocar a própria senha",
            description = "Confere a senha atual, encerra todas as sessões da pessoa (inclusive o cookie das fotos) e devolve um "
                    + "token novo para o aparelho que fez a troca. Senha atual errada conta no mesmo limite de tentativas do login.")
    @ApiResponse(responseCode = "200", description = "Senha trocada; use o token novo")
    @ApiResponse(responseCode = "400", description = "Senha atual errada, ou senha nova curta, longa ou igual à atual")
    @ApiResponse(responseCode = "401", description = "Sem login")
    @ApiResponse(responseCode = "429", description = "Muitas tentativas erradas; a mensagem diz quantos minutos faltam")
    LoginResponse trocarSenha(@Valid TrocaDeSenhaInput input, HttpServletRequest requisicao);

    @Operation(summary = "Dados do usuário logado", description = "Usado pelo front para validar a sessão salva.")
    UsuarioResponse me();
}

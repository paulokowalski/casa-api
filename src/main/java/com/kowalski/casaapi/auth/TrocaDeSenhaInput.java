package com.kowalski.casaapi.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

@Schema(description = "Troca da própria senha")
public record TrocaDeSenhaInput(
        @Schema(description = "Senha de agora", example = "minha-senha")
        @NotEmpty(message = "Informe a senha atual")
        @Size(max = AuthService.MAX_TAMANHO_SENHA, message = "A senha atual pode ter até {max} caracteres") String senhaAtual,
        @Schema(description = "Senha nova, de 8 a 72 caracteres (acento conta por dois) e diferente da atual", example = "outra-senha")
        @NotEmpty(message = "Informe a nova senha") String novaSenha) {
}

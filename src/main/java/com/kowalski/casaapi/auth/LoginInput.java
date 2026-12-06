package com.kowalski.casaapi.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Credenciais de acesso")
public record LoginInput(
        @Schema(description = "E-mail da pessoa", example = "pessoa@exemplo.com") @Size(max = 254) String email,
        @Schema(description = "Senha", example = "minha-senha") @Size(max = 128) String senha) {
}

package com.kowalski.casaapi.auth;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthController implements AuthControllerDoc {

    private final AuthService authService;

    @Override
    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginInput input, HttpServletRequest requisicao) {
        return authService.login(input.email(), input.senha(), requisicao.getRemoteAddr());
    }

    @Override
    @PostMapping("/senha")
    public LoginResponse trocarSenha(@RequestBody TrocaDeSenhaInput input, HttpServletRequest requisicao) {
        return authService.trocarSenha(input.senhaAtual(), input.novaSenha(), requisicao.getRemoteAddr());
    }

    @Override
    @GetMapping("/me")
    public UsuarioResponse me() {
        return authService.usuarioAtual();
    }
}

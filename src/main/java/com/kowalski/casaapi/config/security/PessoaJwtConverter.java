package com.kowalski.casaapi.config.security;

import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PessoaJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String VERSAO_DA_SESSAO = "versao";

    private final PessoaService pessoaService;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long id;
        try {
            id = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException _) {
            throw new BadCredentialsException("Token inválido");
        }
        return pessoaService.porId(id)
                .filter(p -> p.isAtivo() && p.getSenhaHash() != null && p.getVersaoSessao() == versaoDaSessao(jwt))
                .map(p -> new UsuarioAutenticado(p.getId(), p.getNome(), p.getPapel()))
                .orElseThrow(() -> new BadCredentialsException("Acesso encerrado"));
    }

    private static int versaoDaSessao(Jwt jwt) {
        Number versao = jwt.getClaim(VERSAO_DA_SESSAO);
        return versao == null ? 0 : versao.intValue();
    }
}

package com.kowalski.casaapi.config.security;

import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PessoaJwtConverterTest {

    private final PessoaService pessoas = mock(PessoaService.class);
    private final PessoaJwtConverter conversor = new PessoaJwtConverter(pessoas);
    private final Pessoa ana = new Pessoa();

    @BeforeEach
    void pessoa() {
        com(ana, "id", 7L);
        com(ana, "nome", "Ana");
        com(ana, "senhaHash", "hash");
        when(pessoas.porId(7L)).thenReturn(Optional.of(ana));
    }

    private static Jwt token(Integer versao) {
        Jwt.Builder jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("7");
        return versao == null ? jwt.build() : jwt.claim("versao", versao.longValue()).build();
    }

    @Test
    void tokenDaVersaoAtualEntra() {
        com(ana, "versaoSessao", 2);

        assertThat(conversor.convert(token(2))).isInstanceOf(UsuarioAutenticado.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void tokenDeOutraVersaoNaoEntra(int versao) {
        com(ana, "versaoSessao", 2);

        assertThatThrownBy(() -> conversor.convert(token(versao)))
                .isInstanceOf(BadCredentialsException.class).hasMessage("Acesso encerrado");
    }

    @Test
    void tokenAntigoSemVersaoValeAteAPrimeiraTrocaDeSenha() {
        assertThat(conversor.convert(token(null))).isInstanceOf(UsuarioAutenticado.class);

        com(ana, "versaoSessao", 1);
        assertThatThrownBy(() -> conversor.convert(token(null))).isInstanceOf(BadCredentialsException.class);
    }
}

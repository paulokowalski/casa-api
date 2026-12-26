package com.kowalski.casaapi.config.crescimento;

import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IdentidadeCrescimentoTest {

    private final PessoaService pessoas = mock(PessoaService.class);
    private final IdentidadeCrescimento identidade = new IdentidadeCrescimento(new UsuarioLogado(), pessoas);

    @Test
    void pessoaBloqueadaNaoContaComoUsuarioDoCrescimento() {
        when(pessoas.estaAtiva(1L)).thenReturn(true);
        when(pessoas.estaAtiva(2L)).thenReturn(false);

        assertThat(identidade.existe(1L)).isTrue();
        assertThat(identidade.existe(2L)).isFalse();
    }
}

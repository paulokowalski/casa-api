package com.kowalski.casaapi.crescimento.familia;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AcessoFamiliaTest {

    static final long ANA = 1L, BIA = 2L, ESTRANHO = 9L;

    final FamiliaMembroRepository membros = mock(FamiliaMembroRepository.class);
    final long[] logado = {ANA};
    final AcessoFamilia acesso = new AcessoFamilia(membros, () -> logado[0]);

    final UUID familia = UUID.randomUUID();
    final UUID outraFamilia = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(membros.findByFamiliaIdAndUsuarioId(any(), anyLong())).thenReturn(Optional.empty());
        when(membros.findByFamiliaIdAndUsuarioId(familia, ANA)).thenReturn(Optional.of(membro(ANA, PapelFamilia.RESPONSAVEL)));
        when(membros.findByFamiliaIdAndUsuarioId(familia, BIA)).thenReturn(Optional.of(membro(BIA, PapelFamilia.LEITOR)));
    }

    FamiliaMembro membro(long usuario, PapelFamilia papel) {
        FamiliaMembro m = new FamiliaMembro();
        com(m, "familiaId", familia);
        com(m, "usuarioId", usuario);
        com(m, "papel", papel);
        return m;
    }

    @Test
    void papelEhODoUsuarioLogadoNaquelaFamilia() {
        assertThat(acesso.papel(familia)).isEqualTo(PapelFamilia.RESPONSAVEL);
        logado[0] = BIA;
        assertThat(acesso.papel(familia)).isEqualTo(PapelFamilia.LEITOR);
    }

    @Test
    void quemNaoEhMembroNemSabeQueAFamiliaExiste() {
        logado[0] = ESTRANHO;
        assertThatThrownBy(() -> acesso.papel(familia))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Família não encontrada");
        assertThatThrownBy(() -> acesso.exigirLeitura(familia)).isInstanceOf(NaoEncontradoException.class);
        assertThatThrownBy(() -> acesso.exigirEscrita(familia)).isInstanceOf(NaoEncontradoException.class);
    }

    @Test
    void serMembroDeUmaFamiliaNaoDaAcessoAOutra() {
        assertThatThrownBy(() -> acesso.exigirLeitura(outraFamilia)).isInstanceOf(NaoEncontradoException.class);
        assertThat(acesso.podeEscrever(outraFamilia)).isFalse();
    }

    @Test
    void responsavelLeEEscreve() {
        assertThatCode(() -> acesso.exigirLeitura(familia)).doesNotThrowAnyException();
        assertThatCode(() -> acesso.exigirEscrita(familia)).doesNotThrowAnyException();
        assertThat(acesso.podeEscrever(familia)).isTrue();
    }

    @Test
    void leitorLeMasNaoEscreve() {
        logado[0] = BIA;
        assertThatCode(() -> acesso.exigirLeitura(familia)).doesNotThrowAnyException();
        assertThatThrownBy(() -> acesso.exigirEscrita(familia))
                .isInstanceOf(SemPermissaoException.class)
                .hasMessage("Só os responsáveis pela criança podem alterar estes dados");
        assertThat(acesso.podeEscrever(familia)).isFalse();
    }

    @Test
    void podeEscreverDeEstranhoEhFalsoSemLancarErro() {
        logado[0] = ESTRANHO;
        assertThat(acesso.podeEscrever(familia)).isFalse();
    }

    @Test
    void usuarioIdEhODoLogado() {
        logado[0] = BIA;
        assertThat(acesso.usuarioId()).isEqualTo(BIA);
    }
}

package com.kowalski.casaapi.crescimento;

import com.kowalski.casaapi.crescimento.comum.CrescimentoProperties;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaRepository;
import com.kowalski.casaapi.crescimento.familia.*;
import com.kowalski.casaapi.crescimento.foto.*;
import com.kowalski.casaapi.crescimento.identidade.DiretorioUsuarios;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AcessoEFotoServiceTest {

    static final long PAI = 1L, AVO = 2L, ESTRANHO = 9L;
    final UUID familia = UUID.randomUUID();
    final FamiliaMembroRepository membros = mock(FamiliaMembroRepository.class);
    final long[] logado = {PAI};
    final AcessoFamilia acesso = new AcessoFamilia(membros, () -> logado[0]);

    final FotoRepository fotos = mock(FotoRepository.class);
    final CriancaRepository criancas = mock(CriancaRepository.class);
    final FotoStorage storage = mock(FotoStorage.class);
    final ProcessadorImagem processador = spy(new ProcessadorImagem(FotosTest.props(null)));
    final FotoService fotoService = new FotoService(fotos, criancas, acesso, storage, processador, Clock.systemUTC(),
            new org.springframework.transaction.support.TransactionTemplate(org.mockito.Mockito.mock(org.springframework.transaction.PlatformTransactionManager.class)));
    final Crianca crianca = nova(Crianca.class);

    @BeforeEach
    void familia() {
        when(membros.findByFamiliaIdAndUsuarioId(familia, PAI)).thenReturn(Optional.of(membro(PAI, PapelFamilia.RESPONSAVEL)));
        when(membros.findByFamiliaIdAndUsuarioId(familia, AVO)).thenReturn(Optional.of(membro(AVO, PapelFamilia.LEITOR)));
        com(crianca, "id", UUID.randomUUID());
        com(crianca, "familiaId", familia);
        when(criancas.findById(crianca.getId())).thenReturn(Optional.of(crianca));
    }

    FamiliaMembro membro(long usuario, PapelFamilia papel) {
        FamiliaMembro m = nova(FamiliaMembro.class);
        com(m, "familiaId", familia);
        com(m, "usuarioId", usuario);
        com(m, "papel", papel);
        return m;
    }

    @Test
    void responsavelLeEEscreveLeitorSoLeEstranhoNemVe() {
        acesso.exigirEscrita(familia);
        logado[0] = AVO;
        acesso.exigirLeitura(familia);
        assertThat(acesso.podeEscrever(familia)).isFalse();
        assertThatThrownBy(() -> acesso.exigirEscrita(familia)).isInstanceOf(SemPermissaoException.class);
        logado[0] = ESTRANHO;
        assertThatThrownBy(() -> acesso.exigirLeitura(familia)).isInstanceOf(NaoEncontradoException.class);
    }

    @Test
    void naoDeixaAFamiliaSemResponsavel() {
        FamiliaRepository familias = mock(FamiliaRepository.class);
        DiretorioUsuarios usuarios = mock(DiretorioUsuarios.class);
        when(membros.countByFamiliaIdAndPapel(familia, PapelFamilia.RESPONSAVEL)).thenReturn(1L);
        FamiliaService service = new FamiliaService(familias, membros, acesso, usuarios, java.time.Clock.systemUTC());
        assertThatThrownBy(() -> service.removerMembro(familia, PAI)).hasMessageContaining("pelo menos um responsável");
        verify(membros, never()).delete(any());
    }

    @Test
    void leitorNaoEnviaFoto() {
        logado[0] = AVO;
        assertThatThrownBy(() -> fotoService.enviar(crianca.getId(), FotosTest.png(10, 10))).isInstanceOf(SemPermissaoException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void mesmaFotoDuasVezesNaoDuplica() throws IOException {
        byte[] png = FotosTest.png(20, 20);
        Foto existente = nova(Foto.class);
        com(existente, "id", UUID.randomUUID());
        com(existente, "criancaId", crianca.getId());
        com(existente, "largura", 20);
        com(existente, "altura", 20);
        when(fotos.findByCriancaIdAndSha256(eq(crianca.getId()), anyString())).thenReturn(Optional.of(existente));
        var r = fotoService.enviar(crianca.getId(), png);
        assertThat(r.jaExistia()).isTrue();
        assertThat(r.urls().mini()).isEqualTo("/v1/crescimento/fotos/" + existente.getId() + "/arquivo?v=MINI");
        assertThat(r.urls().media()).isEqualTo("/v1/crescimento/fotos/" + existente.getId() + "/arquivo?v=MEDIA");
        assertThat(r.urls().original()).isEqualTo("/v1/crescimento/fotos/" + existente.getId() + "/arquivo?v=ORIGINAL");
        verify(processador, never()).processar(any());
        verifyNoInteractions(storage);
    }

    @Test
    void falhaNoBancoApagaOsArquivosGravados() throws IOException {
        when(fotos.findByCriancaIdAndSha256(any(), anyString())).thenReturn(Optional.empty());
        when(fotos.saveAndFlush(any())).thenThrow(new IllegalStateException("banco fora"));
        assertThatThrownBy(() -> fotoService.enviar(crianca.getId(), FotosTest.png(30, 30))).hasMessage("banco fora");
        verify(storage, times(3)).gravar(startsWith(familia + "/" + crianca.getId() + "/"), any());
        verify(storage, times(3)).apagar(anyString());
    }

    @Test
    void quemEDaFamiliaAbreAFoto() {
        Foto f = fotoDaFamilia();
        Resource arquivo = new ByteArrayResource(new byte[]{1});
        when(storage.ler(f.getChave() + Variante.MEDIA.sufixo())).thenReturn(arquivo);
        logado[0] = AVO;
        assertThat(fotoService.arquivo(f.getId(), Variante.MEDIA)).isSameAs(arquivo);
    }

    @Test
    void quemNaoEDaFamiliaNaoAbreAFoto() {
        Foto f = fotoDaFamilia();
        logado[0] = ESTRANHO;
        assertThatThrownBy(() -> fotoService.arquivo(f.getId(), Variante.MINI)).isInstanceOf(NaoEncontradoException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void fotoQueNaoExisteNaoAbre() {
        assertThatThrownBy(() -> fotoService.arquivo(UUID.randomUUID(), Variante.MINI)).isInstanceOf(NaoEncontradoException.class);
        verifyNoInteractions(storage);
    }

    Foto fotoDaFamilia() {
        Foto f = nova(Foto.class);
        com(f, "id", UUID.randomUUID());
        com(f, "familiaId", familia);
        com(f, "criancaId", crianca.getId());
        com(f, "chave", familia + "/" + crianca.getId() + "/2026/x");
        when(fotos.findById(f.getId())).thenReturn(Optional.of(f));
        return f;
    }

    @Test
    void propriedadesTemPadroes() {
        CrescimentoProperties p = new CrescimentoProperties(null, null);
        assertThat(p.fotoMaxMegapixels()).isEqualTo(16);
    }
}

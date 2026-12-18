package com.kowalski.casaapi.crescimento;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaRepository;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.foto.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FotosDoRegistroTest {

    final FotoRepository fotos = mock(FotoRepository.class);
    final FotoStorage storage = mock(FotoStorage.class);
    final CriancaRepository criancas = mock(CriancaRepository.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final FotoService service = new FotoService(fotos, criancas, acesso, storage,
            mock(ProcessadorImagem.class), Clock.systemUTC(),
            new org.springframework.transaction.support.TransactionTemplate(org.mockito.Mockito.mock(org.springframework.transaction.PlatformTransactionManager.class)));
    final Crianca crianca = nova(Crianca.class);
    final UUID registro = UUID.randomUUID();

    @BeforeEach
    void crianca() {
        com(crianca, "id", UUID.randomUUID());
        com(crianca, "familiaId", UUID.randomUUID());
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void limpar() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    Foto foto(UUID criancaId, UUID registroId) {
        Foto f = nova(Foto.class);
        com(f, "id", UUID.randomUUID());
        com(f, "criancaId", criancaId);
        com(f, "registroId", registroId);
        com(f, "chave", "fam/cri/2026/" + f.getId());
        return f;
    }

    static void confirmarTransacao() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    @Test
    void fotoTiradaDaListaEApagadaEOArquivoSoSomeDepoisDoCommit() {
        Foto fica = foto(crianca.getId(), registro);
        Foto sai = foto(crianca.getId(), registro);
        when(fotos.findAllById(List.of(fica.getId()))).thenReturn(List.of(fica));
        when(fotos.findByRegistroIdOrderByOrdemAsc(registro)).thenReturn(List.of(fica, sai));

        service.definirFotosDoRegistro(crianca, registro, List.of(fica.getId()));

        verify(fotos).delete(sai);
        verify(fotos, never()).delete(fica);
        verifyNoInteractions(storage);
        confirmarTransacao();
        for (Variante v : Variante.values()) verify(storage).apagar(sai.getChave() + v.sufixo());
        verify(storage, never()).apagar(startsWith(fica.getChave()));
        assertThat(fica.getOrdem()).isEqualTo((short) 0);
    }

    @Test
    void fotoDePerfilTiradaDaListaSoSaiDoRegistro() {
        Foto perfil = foto(crianca.getId(), registro);
        com(perfil, "ordem", (short) 0);
        com(crianca, "fotoId", perfil.getId());
        when(fotos.findAllById(List.of())).thenReturn(List.of());
        when(fotos.findByRegistroIdOrderByOrdemAsc(registro)).thenReturn(List.of(perfil));

        service.definirFotosDoRegistro(crianca, registro, List.of());
        confirmarTransacao();

        verify(fotos, never()).delete(any());
        verify(fotos).save(perfil);
        assertThat(perfil.getRegistroId()).isNull();
        assertThat(perfil.getOrdem()).isNull();
        verifyNoInteractions(storage);
    }

    @Test
    void recusaFotoDeOutraCriancaDeOutroRegistroOuInexistente() {
        Foto deOutraCrianca = foto(UUID.randomUUID(), null);
        when(fotos.findAllById(List.of(deOutraCrianca.getId()))).thenReturn(List.of(deOutraCrianca));
        assertThatThrownBy(() -> service.definirFotosDoRegistro(crianca, registro, List.of(deOutraCrianca.getId())))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("não encontrada");

        Foto deOutroRegistro = foto(crianca.getId(), UUID.randomUUID());
        when(fotos.findAllById(List.of(deOutroRegistro.getId()))).thenReturn(List.of(deOutroRegistro));
        assertThatThrownBy(() -> service.definirFotosDoRegistro(crianca, registro, List.of(deOutroRegistro.getId())))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("outro registro");

        UUID inexistente = UUID.randomUUID();
        when(fotos.findAllById(List.of(inexistente))).thenReturn(List.of());
        assertThatThrownBy(() -> service.definirFotosDoRegistro(crianca, registro, List.of(inexistente)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(fotos, never()).delete(any());
        verify(fotos, never()).saveAll(any());
        verifyNoInteractions(storage);
    }

    @Test
    void registroAceitaAte30Fotos() {
        List<Foto> trinta = Stream.generate(() -> foto(crianca.getId(), null)).limit(30).toList();
        List<UUID> ids = trinta.stream().map(Foto::getId).toList();
        when(fotos.findAllById(ids)).thenReturn(trinta);

        service.definirFotosDoRegistro(crianca, registro, ids);

        assertThat(trinta).allMatch(f -> registro.equals(f.getRegistroId()));
        List<UUID> trintaEUma = new ArrayList<>(ids);
        trintaEUma.add(UUID.randomUUID());
        assertThatThrownBy(() -> service.definirFotosDoRegistro(crianca, registro, trintaEUma))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Cada registro pode ter até 30 fotos");
    }

    @Test
    void idsRepetidosENulosNaoContamNoLimiteNemNaOrdem() {
        Foto a = foto(crianca.getId(), null);
        Foto b = foto(crianca.getId(), registro);
        List<UUID> pedido = new ArrayList<>(Arrays.asList(b.getId(), null, a.getId(), b.getId()));
        for (int i = 0; i < 40; i++) pedido.add(a.getId());
        when(fotos.findAllById(List.of(b.getId(), a.getId()))).thenReturn(List.of(a, b));

        service.definirFotosDoRegistro(crianca, registro, pedido);

        assertThat(b.getOrdem()).isEqualTo((short) 0);
        assertThat(a.getOrdem()).isEqualTo((short) 1);
        assertThat(a.getRegistroId()).isEqualTo(registro);
    }

    @Test
    void listaNulaTiraTodasAsFotos() {
        Foto sai = foto(crianca.getId(), registro);
        when(fotos.findAllById(List.of())).thenReturn(List.of());
        when(fotos.findByRegistroIdOrderByOrdemAsc(registro)).thenReturn(List.of(sai));

        service.definirFotosDoRegistro(crianca, registro, null);

        verify(fotos).delete(sai);
    }

    @Test
    void excluirDoRegistroApagaTudoMenosAFotoDePerfil() {
        Foto perfil = foto(crianca.getId(), registro);
        Foto outra = foto(crianca.getId(), registro);
        com(crianca, "fotoId", perfil.getId());
        when(fotos.findByRegistroIdOrderByOrdemAsc(registro)).thenReturn(List.of(perfil, outra));

        service.excluirDoRegistro(crianca, registro);

        verify(fotos).delete(outra);
        verify(fotos, never()).delete(perfil);
        assertThat(perfil.getRegistroId()).isNull();
    }

    @Test
    void excluirAFotoDePerfilTiraAFotoDaCrianca() {
        Foto perfil = foto(crianca.getId(), null);
        com(crianca, "fotoId", perfil.getId());
        when(fotos.findById(perfil.getId())).thenReturn(Optional.of(perfil));
        when(criancas.findById(crianca.getId())).thenReturn(Optional.of(crianca));

        service.excluir(perfil.getId());

        assertThat(crianca.getFotoId()).isNull();
        verify(criancas).saveAndFlush(crianca);
        verify(fotos).delete(perfil);
        verifyNoInteractions(storage);
        confirmarTransacao();
        for (Variante v : Variante.values()) verify(storage).apagar(perfil.getChave() + v.sufixo());
    }

    @Test
    void excluirOutraFotoNaoMexeNaCrianca() {
        Foto f = foto(crianca.getId(), null);
        com(crianca, "fotoId", UUID.randomUUID());
        when(fotos.findById(f.getId())).thenReturn(Optional.of(f));
        when(criancas.findById(crianca.getId())).thenReturn(Optional.of(crianca));

        service.excluir(f.getId());

        assertThat(crianca.getFotoId()).isNotNull();
        verify(criancas, never()).saveAndFlush(any());
        verify(fotos).delete(f);
    }

    @Test
    void leitorNaoExcluiFoto() {
        Foto f = foto(crianca.getId(), null);
        com(f, "familiaId", crianca.getFamiliaId());
        when(fotos.findById(f.getId())).thenReturn(Optional.of(f));
        doThrow(new SemPermissaoException("sem permissão")).when(acesso).exigirEscrita(crianca.getFamiliaId());

        assertThatThrownBy(() -> service.excluir(f.getId())).isInstanceOf(SemPermissaoException.class);

        verify(fotos, never()).delete(any());
        verifyNoInteractions(storage);
    }
}

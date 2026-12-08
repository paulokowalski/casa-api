package com.kowalski.casaapi.crescimento.familia;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.familia.FamiliaDtos.MembroResponse;
import com.kowalski.casaapi.crescimento.familia.FamiliaDtos.NovaFamilia;
import com.kowalski.casaapi.crescimento.familia.FamiliaDtos.NovoMembro;
import com.kowalski.casaapi.crescimento.identidade.DiretorioUsuarios;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class FamiliaServiceTest {

    static final long ANA = 1L, BIA = 2L, CAIO = 3L, ESTRANHO = 9L;
    static final Instant DESDE = Instant.parse("2026-01-10T12:00:00Z");

    final FamiliaRepository familias = mock(FamiliaRepository.class);
    final FamiliaMembroRepository membros = mock(FamiliaMembroRepository.class);
    final DiretorioUsuarios usuarios = mock(DiretorioUsuarios.class);
    final long[] logado = {ANA};
    final AcessoFamilia acesso = new AcessoFamilia(membros, () -> logado[0]);
    final FamiliaService service = new FamiliaService(familias, membros, acesso, usuarios, java.time.Clock.systemUTC());

    final Familia familia = new Familia();
    final List<FamiliaMembro> doGrupo = new ArrayList<>();
    FamiliaMembro ana, bia;

    @BeforeEach
    void preparar() {
        familia.setId(UUID.randomUUID());
        familia.setNome("Família Silva");
        when(familias.findById(familia.getId())).thenReturn(Optional.of(familia));
        when(membros.findByFamiliaIdAndUsuarioId(any(), anyLong())).thenReturn(Optional.empty());
        when(membros.findByFamiliaIdOrderByCriadoEm(familia.getId())).thenReturn(doGrupo);
        ana = membro(ANA, PapelFamilia.RESPONSAVEL);
        bia = membro(BIA, PapelFamilia.LEITOR);
        when(usuarios.nomes(any())).thenReturn(Map.of(ANA, "Ana", BIA, "Bia", CAIO, "Caio"));
        when(usuarios.existe(anyLong())).thenReturn(false);
        when(usuarios.existe(ANA)).thenReturn(true);
        when(usuarios.existe(BIA)).thenReturn(true);
        when(usuarios.existe(CAIO)).thenReturn(true);
    }

    FamiliaMembro membro(long usuario, PapelFamilia papel) {
        FamiliaMembro m = new FamiliaMembro();
        m.setId(UUID.randomUUID());
        m.setFamiliaId(familia.getId());
        m.setUsuarioId(usuario);
        m.setPapel(papel);
        m.setCriadoEm(DESDE);
        doGrupo.add(m);
        when(membros.findByFamiliaIdAndUsuarioId(familia.getId(), usuario)).thenReturn(Optional.of(m));
        return m;
    }

    void responsaveis(long quantos) {
        when(membros.countByFamiliaIdAndPapel(familia.getId(), PapelFamilia.RESPONSAVEL)).thenReturn(quantos);
    }

    @Test
    void criaFamiliaComNomeLimpoEOLogadoEntraComoResponsavel() {
        UUID nova = UUID.randomUUID();
        when(familias.save(any())).thenAnswer(i -> {
            Familia f = i.getArgument(0);
            f.setId(nova);
            return f;
        });
        when(membros.findByFamiliaIdOrderByCriadoEm(nova)).thenAnswer(i -> {
            FamiliaMembro m = new FamiliaMembro();
            m.setFamiliaId(nova);
            m.setUsuarioId(ANA);
            m.setPapel(PapelFamilia.RESPONSAVEL);
            return List.of(m);
        });

        var r = service.criar(new NovaFamilia("  Família Souza  "));

        ArgumentCaptor<Familia> salva = ArgumentCaptor.forClass(Familia.class);
        verify(familias).save(salva.capture());
        assertThat(salva.getValue().getNome()).isEqualTo("Família Souza");
        ArgumentCaptor<FamiliaMembro> membro = ArgumentCaptor.forClass(FamiliaMembro.class);
        verify(membros).save(membro.capture());
        assertThat(membro.getValue().getFamiliaId()).isEqualTo(nova);
        assertThat(membro.getValue().getUsuarioId()).isEqualTo(ANA);
        assertThat(membro.getValue().getPapel()).isEqualTo(PapelFamilia.RESPONSAVEL);
        assertThat(r.id()).isEqualTo(nova);
        assertThat(r.nome()).isEqualTo("Família Souza");
        assertThat(r.meuPapel()).isEqualTo(PapelFamilia.RESPONSAVEL);
    }

    @Test
    void criarSemNomeNaoSalvaNada() {
        assertThatThrownBy(() -> service.criar(null)).hasMessage("Informe o nome da família");
        assertThatThrownBy(() -> service.criar(new NovaFamilia(null))).hasMessage("Informe o nome da família");
        assertThatThrownBy(() -> service.criar(new NovaFamilia("   "))).hasMessage("Informe o nome da família");
        verify(familias, never()).save(any());
        verify(membros, never()).save(any());
    }

    @Test
    void nomeDaFamiliaAceitaAte80CaracteresDepoisDeLimpar() {
        when(familias.save(any())).thenAnswer(i -> i.getArgument(0));
        String oitenta = "A".repeat(80);

        assertThat(service.criar(new NovaFamilia("  " + oitenta + "  ")).nome()).isEqualTo(oitenta);
        assertThatThrownBy(() -> service.criar(new NovaFamilia("A".repeat(81))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("O nome da família pode ter até 80 caracteres");
    }

    @Test
    void minhasListaAsFamiliasDoLogadoComMembrosNomesEPapel() {
        logado[0] = BIA;
        when(familias.doUsuario(BIA)).thenReturn(List.of(familia));

        var lista = service.minhas();

        assertThat(lista).hasSize(1);
        var r = lista.getFirst();
        assertThat(r.id()).isEqualTo(familia.getId());
        assertThat(r.nome()).isEqualTo("Família Silva");
        assertThat(r.meuPapel()).isEqualTo(PapelFamilia.LEITOR);
        assertThat(r.membros()).containsExactly(
                new MembroResponse(ANA, "Ana", PapelFamilia.RESPONSAVEL, DESDE),
                new MembroResponse(BIA, "Bia", PapelFamilia.LEITOR, DESDE));
    }

    @Test
    void minhasVaziaQuandoOLogadoNaoTemFamilia() {
        logado[0] = ESTRANHO;
        when(familias.doUsuario(ESTRANHO)).thenReturn(List.of());

        assertThat(service.minhas()).isEmpty();
    }

    @Test
    void membroSemNomeNoDiretorioApareceComNomeNulo() {
        when(usuarios.nomes(any())).thenReturn(Map.of(ANA, "Ana"));
        when(familias.doUsuario(ANA)).thenReturn(List.of(familia));

        var membrosDaResposta = service.minhas().getFirst().membros();

        assertThat(membrosDaResposta).extracting(MembroResponse::usuarioId).containsExactly(ANA, BIA);
        assertThat(membrosDaResposta.get(1).nome()).isNull();
    }

    @Test
    void idsDoUsuarioDevolveSoOsIds() {
        Familia outra = new Familia();
        outra.setId(UUID.randomUUID());
        when(familias.doUsuario(BIA)).thenReturn(List.of(familia, outra));

        assertThat(service.idsDoUsuarioSemVerificarAcesso(BIA)).containsExactly(familia.getId(), outra.getId());
    }

    @Test
    void responsavelAdicionaNovoMembro() {
        var r = service.salvarMembro(familia.getId(), new NovoMembro(CAIO, PapelFamilia.LEITOR));

        ArgumentCaptor<FamiliaMembro> salvo = ArgumentCaptor.forClass(FamiliaMembro.class);
        verify(membros).save(salvo.capture());
        assertThat(salvo.getValue().getId()).isNull();
        assertThat(salvo.getValue().getFamiliaId()).isEqualTo(familia.getId());
        assertThat(salvo.getValue().getUsuarioId()).isEqualTo(CAIO);
        assertThat(salvo.getValue().getPapel()).isEqualTo(PapelFamilia.LEITOR);
        assertThat(r.id()).isEqualTo(familia.getId());
        assertThat(r.meuPapel()).isEqualTo(PapelFamilia.RESPONSAVEL);
        verify(membros, never()).countByFamiliaIdAndPapel(any(), any());
    }

    @Test
    void membroQueJaExisteTemOPapelTrocadoSemDuplicar() {
        service.salvarMembro(familia.getId(), new NovoMembro(BIA, PapelFamilia.RESPONSAVEL));

        verify(membros).save(bia);
        assertThat(bia.getPapel()).isEqualTo(PapelFamilia.RESPONSAVEL);
    }

    @Test
    void responsavelViraLeitorSeHouverOutroResponsavel() {
        FamiliaMembro caio = membro(CAIO, PapelFamilia.RESPONSAVEL);
        responsaveis(2);

        service.salvarMembro(familia.getId(), new NovoMembro(CAIO, PapelFamilia.LEITOR));

        assertThat(caio.getPapel()).isEqualTo(PapelFamilia.LEITOR);
        verify(membros).save(caio);
    }

    @Test
    void unicoResponsavelNaoPodeVirarLeitor() {
        responsaveis(1);

        assertThatThrownBy(() -> service.salvarMembro(familia.getId(), new NovoMembro(ANA, PapelFamilia.LEITOR)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A família precisa ter pelo menos um responsável");
        assertThat(ana.getPapel()).isEqualTo(PapelFamilia.RESPONSAVEL);
        verify(membros, never()).save(any());
    }

    @Test
    void responsavelContinuarResponsavelNaoConfereContagem() {
        responsaveis(1);

        service.salvarMembro(familia.getId(), new NovoMembro(ANA, PapelFamilia.RESPONSAVEL));

        verify(membros, never()).countByFamiliaIdAndPapel(any(), any());
        verify(membros).save(any());
    }

    @Test
    void leitorNaoAdicionaMembro() {
        logado[0] = BIA;

        assertThatThrownBy(() -> service.salvarMembro(familia.getId(), new NovoMembro(CAIO, PapelFamilia.LEITOR)))
                .isInstanceOf(SemPermissaoException.class);
        verify(membros, never()).save(any());
    }

    @Test
    void estranhoNaoAdicionaMembroNemDescobreAFamilia() {
        logado[0] = ESTRANHO;

        assertThatThrownBy(() -> service.salvarMembro(familia.getId(), new NovoMembro(ESTRANHO, PapelFamilia.RESPONSAVEL)))
                .isInstanceOf(NaoEncontradoException.class);
        verify(membros, never()).save(any());
    }

    @Test
    void salvarMembroExigeUsuarioEPapel() {
        UUID id = familia.getId();
        assertThatThrownBy(() -> service.salvarMembro(id, null)).hasMessage("Informe o usuário e o papel");
        assertThatThrownBy(() -> service.salvarMembro(id, new NovoMembro(null, PapelFamilia.LEITOR)))
                .hasMessage("Informe o usuário e o papel");
        assertThatThrownBy(() -> service.salvarMembro(id, new NovoMembro(CAIO, null)))
                .hasMessage("Informe o usuário e o papel");
        verify(membros, never()).save(any());
    }

    @Test
    void usuarioQueNaoExisteNoLoginNaoEntra() {
        assertThatThrownBy(() -> service.salvarMembro(familia.getId(), new NovoMembro(ESTRANHO, PapelFamilia.LEITOR)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Usuário não encontrado");
        verify(membros, never()).save(any());
    }

    @Test
    void permissaoEhConferidaAntesDeValidarOsDados() {
        logado[0] = BIA;

        assertThatThrownBy(() -> service.salvarMembro(familia.getId(), null)).isInstanceOf(SemPermissaoException.class);
        verify(usuarios, never()).existe(anyLong());
    }

    @Test
    void responsavelRemoveLeitor() {
        service.removerMembro(familia.getId(), BIA);

        verify(membros).delete(bia);
        verify(membros, never()).countByFamiliaIdAndPapel(any(), any());
    }

    @Test
    void leitorPodeSairDaFamilia() {
        logado[0] = BIA;
        service.removerMembro(familia.getId(), BIA);

        verify(membros).delete(bia);
    }

    @Test
    void leitorNaoRemoveOutroMembro() {
        logado[0] = BIA;

        assertThatThrownBy(() -> service.removerMembro(familia.getId(), ANA)).isInstanceOf(SemPermissaoException.class);
        verify(membros, never()).delete(any());
    }

    @Test
    void estranhoNaoRemoveNinguem() {
        logado[0] = ESTRANHO;

        assertThatThrownBy(() -> service.removerMembro(familia.getId(), BIA)).isInstanceOf(NaoEncontradoException.class);
        assertThatThrownBy(() -> service.removerMembro(familia.getId(), ESTRANHO)).isInstanceOf(NaoEncontradoException.class);
        verify(membros, never()).delete(any());
    }

    @Test
    void removerQuemNaoEhMembroDaErro() {
        assertThatThrownBy(() -> service.removerMembro(familia.getId(), CAIO))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Membro não encontrado");
        verify(membros, never()).delete(any());
    }

    @Test
    void responsavelPodeSairSeHouverOutroResponsavel() {
        responsaveis(2);
        service.removerMembro(familia.getId(), ANA);

        verify(membros).delete(ana);
    }

    @Test
    void responsavelRemoveOutroResponsavelSeSobrarAlgum() {
        FamiliaMembro caio = membro(CAIO, PapelFamilia.RESPONSAVEL);
        responsaveis(2);

        service.removerMembro(familia.getId(), CAIO);

        verify(membros).delete(caio);
    }

    @Test
    void ultimoResponsavelNaoSai() {
        responsaveis(1);

        assertThatThrownBy(() -> service.removerMembro(familia.getId(), ANA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A família precisa ter pelo menos um responsável");
        verify(membros, never()).delete(any());
    }
}

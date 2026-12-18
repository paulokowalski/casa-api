package com.kowalski.casaapi.crescimento.crianca;

import com.kowalski.casaapi.support.RelogioQueAvanca;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.crianca.CriancaDtos.CriancaInput;
import com.kowalski.casaapi.crescimento.exame.ExameService;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CriancaServiceTest {

    static final LocalDate HOJE = LocalDate.of(2026, 11, 23);

    final CriancaRepository criancas = mock(CriancaRepository.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final FotoService fotos = mock(FotoService.class);
    final ExameService exames = mock(ExameService.class);
    final Clock relogio = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    final CriancaService service = new CriancaService(criancas, acesso, fotos, exames, relogio);

    final UUID familia = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(criancas.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    static CriancaInput dados(String nome, LocalDate nascimento, Sexo sexo) {
        return new CriancaInput(nome, nascimento, sexo, 39.0, 3.25, 49.5, 34.5, null);
    }

    private Crianca existente() {
        Crianca c = new Crianca();
        com(c, "id", UUID.randomUUID());
        com(c, "familiaId", familia);
        com(c, "nascimento", HOJE.minusMonths(6));
        when(criancas.findById(c.getId())).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void criaNaFamiliaComONomeLimpoECalculaAIdade() {
        var r = service.criar(familia, dados("  Ana  ", HOJE.minusDays(10), Sexo.F));

        ArgumentCaptor<Crianca> salva = ArgumentCaptor.forClass(Crianca.class);
        verify(criancas).save(salva.capture());
        assertThat(salva.getValue().getFamiliaId()).isEqualTo(familia);
        assertThat(salva.getValue().getNome()).isEqualTo("Ana");
        assertThat(r.podeEditar()).isTrue();
        verify(acesso).exigirEscrita(familia);
    }

    @Test
    void semPermissaoDeEscritaNaoCria() {
        doThrow(new SemPermissaoException("sem permissão")).when(acesso).exigirEscrita(familia);
        assertThatThrownBy(() -> service.criar(familia, dados("Ana", HOJE, Sexo.F)))
                .isInstanceOf(SemPermissaoException.class);
        verify(criancas, never()).save(any());
    }

    @Test
    void fotoDePerfilSoDepoisDeCadastrar() {
        var comFoto = new CriancaInput("Ana", HOJE, Sexo.F, null, null, null, null, UUID.randomUUID());
        assertThatThrownBy(() -> service.criar(familia, comFoto)).hasMessageContaining("Envie a foto de perfil depois");
    }

    @Test
    void atualizarConfereQueAFotoEDaMesmaCrianca() {
        Crianca c = existente();
        UUID foto = UUID.randomUUID();
        service.atualizar(c.getId(), new CriancaInput("Ana", c.getNascimento(), Sexo.F, null, null, null, null, foto));

        verify(acesso).exigirEscrita(familia);
        verify(fotos).exigirDaCrianca(foto, c.getId());
        assertThat(c.getFotoId()).isEqualTo(foto);
    }

    @Test
    void carregarCriancaQueNaoExisteFalha() {
        UUID id = UUID.randomUUID();
        when(criancas.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.buscar(id)).isInstanceOf(NaoEncontradoException.class);
    }

    @Test
    void leituraExigeSoPermissaoDeLeitura() {
        Crianca c = existente();
        when(acesso.podeEscrever(familia)).thenReturn(false);

        assertThat(service.buscar(c.getId()).podeEditar()).isFalse();
        verify(acesso).exigirLeitura(familia);
        verify(acesso, never()).exigirEscrita(any());
    }

    @Test
    void excluirTiraAFotoDePerfilAntesDeApagarFotosExamesEACrianca() {
        Crianca c = existente();
        com(c, "fotoId", UUID.randomUUID());

        service.excluir(c.getId());

        InOrder ordem = inOrder(acesso, criancas, fotos, exames);
        ordem.verify(acesso).exigirEscrita(familia);
        ordem.verify(criancas).saveAndFlush(c);
        ordem.verify(fotos).excluirTodasDaCrianca(c.getId());
        ordem.verify(exames).excluirTodosDaCrianca(c.getId());
        ordem.verify(criancas).delete(c);
        assertThat(c.getFotoId()).isNull();
    }

    @Test
    void familiasSemNenhumIdNaoConsultamOBanco() {
        assertThat(service.dasFamiliasSemVerificarAcesso(List.of())).isEmpty();
        verifyNoInteractions(criancas);
    }

    @Test
    void criancaNovaNasceComAAlteracaoIgualACriacao() {
        var comRelogioQueAvanca = new CriancaService(criancas, acesso, fotos, exames,
                new RelogioQueAvanca(Instant.parse("2026-11-23T15:00:00Z")));

        comRelogioQueAvanca.criar(familia, dados("Ana", HOJE.minusDays(10), Sexo.F));

        ArgumentCaptor<Crianca> salva = ArgumentCaptor.forClass(Crianca.class);
        verify(criancas).save(salva.capture());
        assertThat(salva.getValue().getAtualizadoEm()).isEqualTo(salva.getValue().getCriadoEm());
    }
}

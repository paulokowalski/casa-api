package com.kowalski.casaapi.crescimento.crianca;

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

    static CriancaInput aoNascer(Double semanas, Double peso, Double comprimento, Double perimetro) {
        return new CriancaInput("Bebê", HOJE.minusMonths(2), Sexo.F, semanas, peso, comprimento, perimetro, null);
    }

    private Crianca existente() {
        Crianca c = new Crianca();
        c.setId(UUID.randomUUID());
        c.setFamiliaId(familia);
        c.setNascimento(HOJE.minusMonths(6));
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
    void exigeNomeNascimentoESexo() {
        assertThatThrownBy(() -> service.criar(familia, null)).hasMessage("Informe os dados da criança");
        assertThatThrownBy(() -> service.criar(familia, dados("   ", HOJE, Sexo.F))).hasMessage("Informe o nome da criança");
        assertThatThrownBy(() -> service.criar(familia, dados("A".repeat(61), HOJE, Sexo.F)))
                .hasMessage("O nome pode ter até 60 caracteres");
        assertThatThrownBy(() -> service.criar(familia, dados("Ana", null, Sexo.F)))
                .hasMessage("Informe a data de nascimento");
        assertThatThrownBy(() -> service.criar(familia, dados("Ana", HOJE.plusDays(1), Sexo.F)))
                .hasMessage("A data de nascimento não pode ser no futuro");
        assertThatThrownBy(() -> service.criar(familia, dados("Ana", HOJE, null))).hasMessageContaining("Informe o sexo");
        verify(criancas, never()).save(any());
    }

    @Test
    void recusaMedidasDoNascimentoForaDaFaixa() {
        assertThatThrownBy(() -> service.criar(familia, aoNascer(21.0, null, null, null)))
                .hasMessageContaining("idade gestacional");
        assertThatThrownBy(() -> service.criar(familia, aoNascer(null, 3250.0, null, null)))
                .hasMessageContaining("peso ao nascer deve estar em kg");
        assertThatThrownBy(() -> service.criar(familia, aoNascer(null, null, 0.495, null)))
                .hasMessageContaining("comprimento ao nascer deve estar em cm");
        assertThatThrownBy(() -> service.criar(familia, aoNascer(null, null, null, Double.NaN)))
                .hasMessageContaining("perímetro cefálico ao nascer");
        service.criar(familia, aoNascer(22.0, 0.3, 20.0, 18.0));
        service.criar(familia, aoNascer(44.0, 7.0, 65.0, 45.0));
        service.criar(familia, aoNascer(null, null, null, null));
        verify(criancas, times(3)).save(any());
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
        c.setFotoId(UUID.randomUUID());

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
}

package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.agenda.GoogleDtos.Calendario;
import com.kowalski.casaapi.agenda.GoogleDtos.ConclusaoConexao;
import com.kowalski.casaapi.agenda.GoogleDtos.Token;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.support.Login;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ConexaoGoogleTest {

    final ContaGoogleRepository contas = mock(ContaGoogleRepository.class);
    final EventoGoogleRepository eventos = mock(EventoGoogleRepository.class);
    final ItemEnviadoGoogleRepository enviados = mock(ItemEnviadoGoogleRepository.class);
    final GoogleApi google = mock(GoogleApi.class);
    final CofreDeTokens cofre = mock(CofreDeTokens.class);
    final SincronizacaoGoogle sincronizacao = mock(SincronizacaoGoogle.class);
    final GoogleProperties props = new GoogleProperties("id", "segredo", "chave", null);
    final ConexaoGoogle service = new ConexaoGoogle(contas, eventos, enviados, google, cofre, props, sincronizacao,
            new UsuarioLogado(), new TransactionTemplate(mock(PlatformTransactionManager.class)),
            Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC));

    @BeforeEach
    void logar() {
        Login.como(7L, "Paulo", Papel.USUARIO);
        when(contas.findById(7L)).thenReturn(Optional.empty());
        when(cofre.cifrar(anyString())).thenAnswer(i -> "cifrado(" + i.getArgument(0) + ")");
        doAnswer(i -> {
            i.<Runnable>getArgument(0).run();
            return null;
        }).when(sincronizacao).semSincronizarAoMesmoTempo(any());
    }

    @AfterEach
    void sair() {
        Login.sair();
    }

    String estadoDoPedido() {
        when(google.urlDeAutorizacao(anyString(), anyString())).thenAnswer(i -> "https://accounts.google.com/x?state=" + i.getArgument(0));
        String url = service.iniciar().url();
        return UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst("state");
    }

    @Test
    void leOCodigoDoEnderecoColado() {
        var c = ConexaoGoogle.lerCodigo("http://127.0.0.1/?state=abc&code=4%2F0AbCdEf_gh&scope=https://www.googleapis.com/auth/calendar.readonly");

        assertThat(c.codigo()).isEqualTo("4/0AbCdEf_gh");
        assertThat(c.estado()).isEqualTo("abc");
        assertThat(ConexaoGoogle.lerCodigo("127.0.0.1/?code=4%2FXyz1234567&state=s").codigo()).isEqualTo("4/Xyz1234567");
        assertThat(ConexaoGoogle.lerCodigo(" 4/0AbCdEfGhIj ").estado()).isNull();
    }

    @Test
    void enderecoSemCodigoOuComErroERecusado() {
        assertThatThrownBy(() -> ConexaoGoogle.lerCodigo("http://127.0.0.1/?error=access_denied&state=x"))
                .hasMessageContaining("não foi autorizado");
        assertThatThrownBy(() -> ConexaoGoogle.lerCodigo("oi")).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> ConexaoGoogle.lerCodigo(" ")).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void desafioPkceDaRfc7636() {
        assertThat(ConexaoGoogle.desafio("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
                .isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
    }

    @Test
    void concluiGuardandoOAcessoCifradoEComecaASincronizar() {
        String estado = estadoDoPedido();
        when(google.trocarCodigo(eq("4/codigo123"), anyString())).thenReturn(new Token("acesso", "1//refresh"));
        when(google.calendarios("acesso")).thenReturn(List.of(new Calendario("eu@gmail.com", "eu", true, true, "owner")));

        service.concluir(new ConclusaoConexao("http://127.0.0.1/?state=" + estado + "&code=4%2Fcodigo123"));

        verify(contas).save(argThat(c -> c.getPessoaId() == 7L && c.getEmail().equals("eu@gmail.com")
                && c.getRefreshTokenCifrado().equals("cifrado(1//refresh)")));
        verify(sincronizacao).sincronizarEmSegundoPlano(7L);
    }

    @Test
    void enderecoDeOutroPedidoERecusado() {
        estadoDoPedido();

        assertThatThrownBy(() -> service.concluir(new ConclusaoConexao("http://127.0.0.1/?state=outro&code=4%2Fcodigo123")))
                .hasMessageContaining("outro pedido");
        verify(google, never()).trocarCodigo(anyString(), anyString());
    }

    @Test
    void semPedidoAntesNaoConclui() {
        assertThatThrownBy(() -> service.concluir(new ConclusaoConexao("4/codigo1234567"))).hasMessageContaining("expirou");
    }

    @Test
    void semAcessoPermanenteAvisaComoResolver() {
        String estado = estadoDoPedido();
        when(google.trocarCodigo(anyString(), anyString())).thenReturn(new Token("acesso", null));

        assertThatThrownBy(() -> service.concluir(new ConclusaoConexao("http://127.0.0.1/?state=" + estado + "&code=4%2Fabc12345678")))
                .hasMessageContaining("myaccount.google.com/permissions");
        verify(contas, never()).save(any());
    }

    @Test
    void desconectarLimpaTudoSemSincronizacaoRodandoAoMesmoTempo() {
        ContaGoogle conta = new ContaGoogle(7L, "cifrado", "eu@gmail.com", Instant.EPOCH);
        conta.usarCalendarioCasa("casa-id");
        when(contas.findById(7L)).thenReturn(Optional.of(conta));
        when(cofre.decifrar("cifrado")).thenReturn("refresh");
        when(google.acesso("refresh")).thenReturn("acesso");

        service.desconectar();

        var ordem = inOrder(sincronizacao, google, eventos, enviados, contas);
        ordem.verify(sincronizacao).semSincronizarAoMesmoTempo(any());
        ordem.verify(google).excluirCalendario("acesso", "casa-id");
        ordem.verify(google).revogar("refresh");
        ordem.verify(eventos).apagarDaPessoa(7L);
        ordem.verify(enviados).apagarDaPessoa(7L);
        ordem.verify(contas).deleteById(7L);
    }

    @Test
    void semCredencialNoServidorNaoComeca() {
        var semGoogle = new ConexaoGoogle(contas, eventos, enviados, google, cofre, new GoogleProperties(null, null, null, null),
                sincronizacao, new UsuarioLogado(), new TransactionTemplate(mock(PlatformTransactionManager.class)), Clock.systemUTC());

        assertThat(semGoogle.estado().disponivel()).isFalse();
        assertThatThrownBy(semGoogle::iniciar).hasMessageContaining("não está configurado");
    }
}

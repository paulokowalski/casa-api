package com.kowalski.casaapi.auth;

import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.config.security.AuthProperties;
import com.kowalski.casaapi.config.security.JwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private static final String ORIGEM = "100.64.0.10";
    private static final String ATACANTE = "100.64.0.99";
    private static final String SEGREDO = "segredo-de-teste-com-mais-de-32-caracteres";

    private final BCryptPasswordEncoder encoder = spy(new BCryptPasswordEncoder(4));
    private final PessoaService repo = mock(PessoaService.class);
    private final RelogioAjustavel relogio = new RelogioAjustavel(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    private JwtConfig jwtConfig;
    private AuthService service;
    private Pessoa ana;

    @BeforeEach
    void setUp() {
        AuthProperties props = new AuthProperties(new AuthProperties.Jwt(SEGREDO, 8));
        jwtConfig = new JwtConfig(props);
        service = new AuthService(repo, new UsuarioLogado(), encoder, jwtConfig.jwtEncoder(), props, relogio);

        ana = new Pessoa();
        com(ana, "id", 7L);
        com(ana, "nome", "Ana");
        com(ana, "email", "ana@exemplo.com");
        ana.definirPapel(Papel.USUARIO);
        com(ana, "senhaHash", encoder.encode("senha-certa"));
        when(repo.porEmail(anyString())).thenReturn(Optional.empty());
        when(repo.porEmail("ana@exemplo.com")).thenReturn(Optional.of(ana));
    }

    @Test
    void loginCertoGeraTokenComOIdDaPessoa() {
        LoginResponse resp = entrar("ana@exemplo.com", "senha-certa");

        Jwt jwt = jwtConfig.jwtDecoder().decode(resp.token());
        assertThat(jwt.getSubject()).isEqualTo("7");
        assertThat(resp.usuario().papel()).isEqualTo(Papel.USUARIO);
        assertThat(resp.expiraEm()).isEqualTo(relogio.instant().plus(Duration.ofHours(8)));
    }

    @Test
    void senhaErradaEEmailInexistenteDaoAMesmaMensagem() {
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "errada"))
                .isInstanceOf(BadCredentialsException.class).hasMessage("E-mail ou senha incorretos.");
        assertThatThrownBy(() -> entrar("ninguem@exemplo.com", "x"))
                .isInstanceOf(BadCredentialsException.class).hasMessage("E-mail ou senha incorretos.");
    }

    @Test
    void pessoaSemSenhaOuInativaNaoEntra() {
        ana.desativar();
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa")).isInstanceOf(BadCredentialsException.class);

        ana.ativar();
        com(ana, "senhaHash", null);
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa")).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void cincoErrosBloqueiamPorQuinzeMinutos() {
        for (int i = 0; i < AuthService.MAX_TENTATIVAS; i++) {
            assertThatThrownBy(() -> entrar("ANA@exemplo.com", "errada")).isInstanceOf(BadCredentialsException.class);
        }
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa")).isInstanceOf(LockedException.class);

        relogio.avancar(AuthService.BLOQUEIO.plusSeconds(1));
        assertThat(entrar("ana@exemplo.com", "senha-certa").token()).isNotBlank();
    }

    @Test
    void emailInexistenteTambemConfereASenhaParaODemorarOMesmo() {
        assertThatThrownBy(() -> entrar("ninguem@exemplo.com", "qualquer"))
                .isInstanceOf(BadCredentialsException.class);

        verify(encoder).matches(eq("qualquer"), anyString());
    }

    @Test
    void emailOuSenhaGrandesDemaisNemSaoConferidos() {
        String grande = "a".repeat(AuthService.MAX_TAMANHO_EMAIL + 1);
        assertThatThrownBy(() -> entrar(grande, "x")).isInstanceOf(BadCredentialsException.class);
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "s".repeat(AuthService.MAX_TAMANHO_SENHA + 1)))
                .isInstanceOf(BadCredentialsException.class);

        assertThat(service.emailsComErro()).isZero();
    }

    @Test
    void tentativasErradasAntigasSaemDoControle() {
        for (int i = 0; i < 3; i++) {
            int n = i;
            assertThatThrownBy(() -> entrar("pessoa" + n + "@exemplo.com", "x")).isInstanceOf(BadCredentialsException.class);
        }
        relogio.avancar(AuthService.BLOQUEIO.plusSeconds(1));
        assertThatThrownBy(() -> entrar("outra@exemplo.com", "x")).isInstanceOf(BadCredentialsException.class);

        assertThat(service.emailsComErro()).isEqualTo(1);
    }

    @Test
    void muitosErrosDaMesmaOrigemBloqueiamSoEssaOrigemPorQuinzeMinutos() {
        for (int i = 0; i < AuthService.MAX_ERROS_POR_ORIGEM; i++) {
            int n = i;
            assertThatThrownBy(() -> service.login("pessoa" + n + "@exemplo.com", "senha-comum", ATACANTE))
                    .isInstanceOf(BadCredentialsException.class);
        }
        assertThatThrownBy(() -> service.login("ana@exemplo.com", "senha-certa", ATACANTE)).isInstanceOf(LockedException.class);
        assertThat(entrar("ana@exemplo.com", "senha-certa").token()).isNotBlank();

        relogio.avancar(AuthService.BLOQUEIO.plusSeconds(1));
        assertThat(service.login("ana@exemplo.com", "senha-certa", ATACANTE).token()).isNotBlank();
    }

    private LoginResponse entrar(String email, String senha) {
        return service.login(email, senha, ORIGEM);
    }

    @Test
    void segredoCurtoImpedeASubida() {
        assertThatThrownBy(() -> JwtConfig.chave("curto")).isInstanceOf(IllegalStateException.class);
    }

    static class RelogioAjustavel extends Clock {
        private Instant agora;

        RelogioAjustavel(Instant agora) {
            this.agora = agora;
        }

        void avancar(Duration d) {
            agora = agora.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}

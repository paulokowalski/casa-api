package com.kowalski.casaapi.auth;

import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioAutenticado;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.config.security.AuthProperties;
import com.kowalski.casaapi.config.security.JwtConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
    private AuthProperties props;
    private JwtConfig jwtConfig;
    private AuthService service;
    private Pessoa ana;

    @BeforeEach
    void setUp() {
        props = new AuthProperties(new AuthProperties.Jwt(SEGREDO, 8));
        jwtConfig = new JwtConfig(props);

        ana = new Pessoa();
        com(ana, "id", 7L);
        com(ana, "nome", "Ana");
        com(ana, "email", "ana@exemplo.com");
        ana.definirPapel(Papel.USUARIO);
        com(ana, "senhaHash", encoder.encode("senha-certa"));
        comCadastroDe("ana@exemplo.com");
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

    @Test
    void bloqueioDizQuantosMinutosFaltam() {
        errarCincoVezes();
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa"))
                .hasMessage("Muitas tentativas erradas. Tente de novo em 15 minutos.");

        relogio.avancar(Duration.ofMinutes(12).plusSeconds(30));
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa"))
                .hasMessage("Muitas tentativas erradas. Tente de novo em 3 minutos.");

        relogio.avancar(Duration.ofMinutes(2));
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa"))
                .hasMessage("Muitas tentativas erradas. Tente de novo em 1 minuto.");
    }

    @Test
    void comPessoaEOrigemBloqueadasValeOPrazoMaior() {
        errarCincoVezes();
        relogio.avancar(Duration.ofMinutes(5));
        for (int i = 0; i < AuthService.MAX_ERROS_POR_ORIGEM; i++) {
            int n = i;
            assertThatThrownBy(() -> service.login("pessoa" + n + "@exemplo.com", "x", ATACANTE)).isInstanceOf(BadCredentialsException.class);
        }

        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa")).hasMessageContaining("em 10 minutos");
        assertThatThrownBy(() -> service.login("ana@exemplo.com", "senha-certa", ATACANTE)).hasMessageContaining("em 15 minutos");
        assertThatThrownBy(() -> service.login("bruno@exemplo.com", "x", ATACANTE)).hasMessageContaining("em 15 minutos");
    }

    @Test
    void senhaNovaDefinidaPeloAdminLiberaOLoginBloqueado() {
        errarCincoVezes();
        ana.definirSenha("senha-do-admin", encoder);

        assertThat(entrar("ana@exemplo.com", "senha-do-admin").token()).isNotBlank();
    }

    @Test
    void tokenLevaAVersaoDaSessao() {
        com(ana, "versaoSessao", 4);

        assertThat(versaoDe(entrar("ana@exemplo.com", "senha-certa"))).isEqualTo(4);
    }

    @Test
    void trocarASenhaGravaANovaSobeAVersaoEDevolveTokenNovo() {
        logarAna();

        LoginResponse resp = service.trocarSenha("senha-certa", "senha-nova-1", ORIGEM);

        assertThat(encoder.matches("senha-nova-1", ana.getSenhaHash())).isTrue();
        assertThat(ana.getVersaoSessao()).isEqualTo(1);
        assertThat(versaoDe(resp)).isEqualTo(1);
        assertThat(resp.usuario().id()).isEqualTo(7L);
        assertThat(resp.expiraEm()).isEqualTo(relogio.instant().plus(Duration.ofHours(8)));
    }

    @Test
    void senhaAtualErradaNaoTrocaEContaNoLimiteDoLogin() {
        logarAna();
        for (int i = 0; i < AuthService.MAX_TENTATIVAS; i++) {
            assertThatThrownBy(() -> service.trocarSenha("errada", "senha-nova-1", ORIGEM))
                    .isInstanceOf(RegraDeNegocioException.class).hasMessage("A senha atual não confere.");
        }

        assertThatThrownBy(() -> service.trocarSenha("senha-certa", "senha-nova-1", ORIGEM)).isInstanceOf(LockedException.class);
        assertThatThrownBy(() -> entrar("ana@exemplo.com", "senha-certa")).isInstanceOf(LockedException.class);
        assertThat(ana.getVersaoSessao()).isZero();
        assertThat(encoder.matches("senha-certa", ana.getSenhaHash())).isTrue();
    }

    @Test
    void senhaNovaIgualOuForaDoTamanhoNaoTroca() {
        logarAna();

        assertThatThrownBy(() -> service.trocarSenha("senha-certa", "senha-certa", ORIGEM))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("A nova senha precisa ser diferente da atual.");
        assertThatThrownBy(() -> service.trocarSenha("senha-certa", "1234567", ORIGEM)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.trocarSenha("senha-certa", "a".repeat(73), ORIGEM)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(ana.getVersaoSessao()).isZero();
        assertThat(service.emailsComErro()).isZero();
    }

    @Test
    void enderecoBloqueadoNaoTrocaASenhaEErroNaTrocaContaParaOEndereco() {
        logarAna();
        for (int i = 0; i < AuthService.MAX_ERROS_POR_ORIGEM - 1; i++) {
            int n = i;
            assertThatThrownBy(() -> service.login("pessoa" + n + "@exemplo.com", "x", ATACANTE)).isInstanceOf(BadCredentialsException.class);
        }
        assertThatThrownBy(() -> service.trocarSenha("errada", "senha-nova-1", ATACANTE)).isInstanceOf(RegraDeNegocioException.class);

        assertThatThrownBy(() -> service.trocarSenha("senha-certa", "senha-nova-1", ATACANTE)).isInstanceOf(LockedException.class);
        assertThat(ana.getVersaoSessao()).isZero();
        assertThat(service.trocarSenha("senha-certa", "senha-nova-1", ORIGEM).token()).isNotBlank();
    }

    @Test
    void pessoaExcluidaComASessaoAbertaNaoTrocaASenha() {
        logarAna();
        when(repo.paraAlterar(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.trocarSenha("senha-certa", "senha-nova-1", ORIGEM))
                .isInstanceOf(BadCredentialsException.class).hasMessage("Sessão inválida");
    }

    @ParameterizedTest
    @ValueSource(strings = {"7:0", "7", "ana@exemplo.com:0", "ANA@EXEMPLO.COM:0"})
    void textoDigitadoNoEmailNaoBloqueiaOutraPessoa(String digitado) {
        logarAna();
        for (int i = 0; i < AuthService.MAX_TENTATIVAS; i++) {
            assertThatThrownBy(() -> entrar(digitado, "x")).isInstanceOf(BadCredentialsException.class);
        }

        assertThat(entrar("ana@exemplo.com", "senha-certa").token()).isNotBlank();
        assertThat(service.trocarSenha("senha-certa", "senha-nova-1", ORIGEM).token()).isNotBlank();
    }

    @ParameterizedTest
    @CsvSource({
            "mari@exemplo.com, mar\u0131@exemplo.com",
            "mar\u0131@exemplo.com, mari@exemplo.com",
            "cristina@exemplo.com, cri\ufb06ina@exemplo.com",
            "cri\ufb06ina@exemplo.com, cristina@exemplo.com",
            "vanessa@exemplo.com, vane\u00dfa@exemplo.com",
            "vane\u00dfa@exemplo.com, vanessa@exemplo.com"})
    void outraGrafiaDoEmailBloqueiaIgualComOuSemCadastro(String errada, String depois) {
        com(ana, "versaoSessao", 1);
        for (String cadastrado : List.of("ninguem@exemplo.com", "mari@exemplo.com", "cristina@exemplo.com", "vanessa@exemplo.com")) {
            comCadastroDe(cadastrado);
            for (int i = 0; i < AuthService.MAX_TENTATIVAS; i++) {
                assertThatThrownBy(() -> entrar(errada, "errada")).isInstanceOf(BadCredentialsException.class);
            }

            assertThatThrownBy(() -> entrar(depois, "errada")).as(cadastrado).isInstanceOf(LockedException.class);
        }
    }

    private void comCadastroDe(String cadastrado) {
        service = new AuthService(repo, new UsuarioLogado(), encoder, jwtConfig.jwtEncoder(), props, relogio);
        when(repo.porEmail(anyString())).thenAnswer(i -> Optional.of(ana)
                .filter(_ -> i.<String>getArgument(0).equalsIgnoreCase(cadastrado)));
    }

    private void logarAna() {
        when(repo.paraAlterar(7L)).thenReturn(Optional.of(ana));
        SecurityContextHolder.getContext().setAuthentication(new UsuarioAutenticado(7L, "Ana", Papel.USUARIO));
    }

    @AfterEach
    void sair() {
        SecurityContextHolder.clearContext();
    }

    private void errarCincoVezes() {
        for (int i = 0; i < AuthService.MAX_TENTATIVAS; i++) {
            assertThatThrownBy(() -> entrar("ana@exemplo.com", "errada")).isInstanceOf(BadCredentialsException.class);
        }
    }

    private int versaoDe(LoginResponse resp) {
        Number versao = jwtConfig.jwtDecoder().decode(resp.token()).getClaim("versao");
        return versao.intValue();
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

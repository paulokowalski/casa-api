package com.kowalski.casaapi.auth;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.config.security.PessoaJwtConverter;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import com.kowalski.casaapi.config.security.AuthProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

@Slf4j
@Service
public class AuthService {

    static final int MAX_TENTATIVAS = 5;
    static final Duration BLOQUEIO = Duration.ofMinutes(15);
    static final int MAX_ERROS_POR_ORIGEM = 20;
    static final int MAX_TAMANHO_EMAIL = 254;
    static final int MAX_TAMANHO_SENHA = 128;
    private static final String CREDENCIAIS_INVALIDAS = "E-mail ou senha incorretos.";

    private final PessoaService pessoaService;
    private final UsuarioLogado usuarioLogado;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration validade;
    private final Clock clock;
    private final String hashSemPessoa;

    private final Map<Conta, Tentativas> tentativas = new ConcurrentHashMap<>();
    private final Map<String, Tentativas> tentativasPorOrigem = new ConcurrentHashMap<>();

    private record Tentativas(int erros, Instant ultimoErro, Instant bloqueadoAte) {

        boolean bloqueado(Instant agora) {
            return bloqueadoAte != null && agora.isBefore(bloqueadoAte);
        }

        boolean vencida(Instant agora) {
            return !bloqueado(agora) && !agora.isBefore(ultimoErro.plus(BLOQUEIO));
        }
    }

    public AuthService(PessoaService pessoaService, UsuarioLogado usuarioLogado, PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder, AuthProperties props, Clock clock) {
        this.pessoaService = pessoaService;
        this.usuarioLogado = usuarioLogado;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        Integer horas = props.jwt() == null ? null : props.jwt().expiracaoHoras();
        this.validade = Duration.ofHours(horas == null || horas <= 0 ? 8 : horas);
        this.clock = clock;
        this.hashSemPessoa = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(String email, String senha, String origem) {
        if (email == null || email.isBlank() || senha == null || senha.isEmpty()
                || email.length() > MAX_TAMANHO_EMAIL || senha.length() > MAX_TAMANHO_SENHA) {
            throw new BadCredentialsException(CREDENCIAIS_INVALIDAS);
        }
        Instant agora = clock.instant();
        String emailNormalizado = normalizar(email);
        Optional<Pessoa> cadastrada = pessoaService.porEmail(emailNormalizado);
        Conta conta = new Conta(emailNormalizado, cadastrada.map(Pessoa::getVersaoSessao).orElse(0));
        exigirDesbloqueado(conta, origem, agora);

        Pessoa pessoa = cadastrada
                .filter(p -> p.isAtivo() && p.getSenhaHash() != null)
                .orElse(null);
        String hash = pessoa == null ? hashSemPessoa : pessoa.getSenhaHash();
        if (!passwordEncoder.matches(senha, hash)) {
            pessoa = null;
        }

        if (pessoa == null) {
            registrarErro(conta, origem, agora);
            throw new BadCredentialsException(CREDENCIAIS_INVALIDAS);
        }
        tentativas.remove(conta);
        return novaSessao(pessoa, agora);
    }

    private LoginResponse novaSessao(Pessoa pessoa, Instant agora) {
        Instant expira = agora.plus(validade);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("casa-api")
                .subject(String.valueOf(pessoa.getId()))
                .issuedAt(agora)
                .expiresAt(expira)
                .claim("papel", pessoa.getPapel().name())
                .claim(PessoaJwtConverter.VERSAO_DA_SESSAO, pessoa.getVersaoSessao())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        return new LoginResponse(token, expira, UsuarioResponse.de(pessoa));
    }

    @Transactional
    public LoginResponse trocarSenha(String senhaAtual, String novaSenha, String origem) {
        Pessoa pessoa = pessoaService.paraAlterar(usuarioLogado.atual().getPessoaId())
                .orElseThrow(() -> new BadCredentialsException("Sessão inválida"));
        Instant agora = clock.instant();
        Conta conta = new Conta(normalizar(pessoa.getEmail()), pessoa.getVersaoSessao());
        exigirDesbloqueado(conta, origem, agora);
        if (!passwordEncoder.matches(senhaAtual, pessoa.getSenhaHash())) {
            registrarErro(conta, origem, agora);
            throw new RegraDeNegocioException("A senha atual não confere.");
        }
        Regra.exigir(!novaSenha.equals(senhaAtual), "A nova senha precisa ser diferente da atual.");
        pessoa.definirSenha(novaSenha, passwordEncoder);
        tentativas.remove(conta);
        return novaSessao(pessoa, agora);
    }

    private record Conta(String email, int versaoSessao) {
    }

    private static String normalizar(String email) {
        return email.trim().toUpperCase(Locale.ROOT);
    }

    private void exigirDesbloqueado(Conta conta, String origem, Instant agora) {
        Stream.of(Optional.ofNullable(tentativas.get(conta)), Optional.ofNullable(tentativasPorOrigem.get(origem)))
                .flatMap(Optional::stream)
                .filter(t -> t.bloqueado(agora))
                .map(Tentativas::bloqueadoAte)
                .max(Comparator.naturalOrder())
                .ifPresent(ate -> {
                    long minutos = Duration.between(agora, ate).plusSeconds(59).toMinutes();
                    throw new LockedException("Muitas tentativas erradas. Tente de novo em "
                            + (minutos <= 1 ? "1 minuto." : minutos + " minutos."));
                });
    }

    @Transactional(readOnly = true)
    public UsuarioResponse usuarioAtual() {
        return pessoaService.porId(usuarioLogado.atual().getPessoaId())
                .map(UsuarioResponse::de)
                .orElseThrow(() -> new BadCredentialsException("Sessão inválida"));
    }

    private void registrarErro(Conta conta, String origem, Instant agora) {
        tentativas.values().removeIf(t -> t.vencida(agora));
        tentativasPorOrigem.values().removeIf(t -> t.vencida(agora));
        contarErro(tentativas, conta, MAX_TENTATIVAS, agora);
        Tentativas daOrigem = contarErro(tentativasPorOrigem, origem, MAX_ERROS_POR_ORIGEM, agora);
        if (daOrigem.erros() == MAX_ERROS_POR_ORIGEM) {
            log.warn("Login bloqueado por {} minutos para a origem {} depois de {} senhas erradas",
                    BLOQUEIO.toMinutes(), origem, MAX_ERROS_POR_ORIGEM);
        }
    }

    private static <C> Tentativas contarErro(Map<C, Tentativas> mapa, C chave, int limite, Instant agora) {
        return mapa.compute(chave, (k, atual) -> {
            int erros = (atual == null || atual.vencida(agora) || (atual.bloqueadoAte() != null && !atual.bloqueado(agora)))
                    ? 1 : atual.erros() + 1;
            return new Tentativas(erros, agora, erros >= limite ? agora.plus(BLOQUEIO) : null);
        });
    }

    int emailsComErro() {
        return tentativas.size();
    }
}

package com.kowalski.casaapi.auth;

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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class AuthService {

    static final int MAX_TENTATIVAS = 5;
    static final Duration BLOQUEIO = Duration.ofMinutes(15);
    static final int MAX_ERROS_POR_ORIGEM = 20;
    static final int MAX_TAMANHO_EMAIL = 254;
    static final int MAX_TAMANHO_SENHA = 128;
    private static final String CREDENCIAIS_INVALIDAS = "E-mail ou senha incorretos.";
    private static final String MUITAS_TENTATIVAS = "Muitas tentativas erradas. Tente de novo em 15 minutos.";

    private final PessoaService pessoaService;
    private final UsuarioLogado usuarioLogado;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration validade;
    private final Clock clock;
    private final String hashSemPessoa;

    private final Map<String, Tentativas> tentativas = new ConcurrentHashMap<>();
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
        String chave = email.trim().toLowerCase(Locale.ROOT);
        Instant agora = clock.instant();

        Tentativas t = tentativas.get(chave);
        Tentativas daOrigem = tentativasPorOrigem.get(origem);
        if ((t != null && t.bloqueado(agora)) || (daOrigem != null && daOrigem.bloqueado(agora))) {
            throw new LockedException(MUITAS_TENTATIVAS);
        }

        Pessoa pessoa = pessoaService.porEmail(email)
                .filter(p -> p.isAtivo() && p.getSenhaHash() != null)
                .orElse(null);
        String hash = pessoa == null ? hashSemPessoa : pessoa.getSenhaHash();
        if (!passwordEncoder.matches(senha, hash)) {
            pessoa = null;
        }

        if (pessoa == null) {
            registrarErro(chave, origem, agora);
            throw new BadCredentialsException(CREDENCIAIS_INVALIDAS);
        }
        tentativas.remove(chave);

        Instant expira = agora.plus(validade);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("casa-api")
                .subject(String.valueOf(pessoa.getId()))
                .issuedAt(agora)
                .expiresAt(expira)
                .claim("papel", pessoa.getPapel().name())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        return new LoginResponse(token, expira, UsuarioResponse.de(pessoa));
    }

    @Transactional(readOnly = true)
    public UsuarioResponse usuarioAtual() {
        return pessoaService.porId(usuarioLogado.atual().getPessoaId())
                .map(UsuarioResponse::de)
                .orElseThrow(() -> new BadCredentialsException("Sessão inválida"));
    }

    private void registrarErro(String chave, String origem, Instant agora) {
        tentativas.values().removeIf(t -> t.vencida(agora));
        tentativasPorOrigem.values().removeIf(t -> t.vencida(agora));
        contarErro(tentativas, chave, MAX_TENTATIVAS, agora);
        Tentativas daOrigem = contarErro(tentativasPorOrigem, origem, MAX_ERROS_POR_ORIGEM, agora);
        if (daOrigem.erros() == MAX_ERROS_POR_ORIGEM) {
            log.warn("Login bloqueado por {} minutos para a origem {} depois de {} senhas erradas",
                    BLOQUEIO.toMinutes(), origem, MAX_ERROS_POR_ORIGEM);
        }
    }

    private static Tentativas contarErro(Map<String, Tentativas> mapa, String chave, int limite, Instant agora) {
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

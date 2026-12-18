package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.agenda.GoogleDtos.*;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConexaoGoogle {

    static final Duration VALIDADE_DO_PEDIDO = Duration.ofMinutes(15);

    record Pendente(String estado, String verificador, Instant criadoEm) {
    }

    record Codigo(String codigo, String estado) {
    }

    private final ContaGoogleRepository contas;
    private final EventoGoogleRepository eventos;
    private final ItemEnviadoGoogleRepository enviados;
    private final GoogleApi google;
    private final CofreDeTokens cofre;
    private final GoogleProperties props;
    private final SincronizacaoGoogle sincronizacao;
    private final UsuarioLogado usuarioLogado;
    private final TransactionTemplate tx;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();
    private final Map<Long, Pendente> pendentes = new ConcurrentHashMap<>();

    public EstadoGoogle estado() {
        return contas.findById(eu())
                .map(c -> new EstadoGoogle(props.configurado(), true, c.getEmail(), c.getSincronizadoEm(), c.getErro()))
                .orElse(new EstadoGoogle(props.configurado(), false, null, null, null));
    }

    public InicioConexao iniciar() {
        exigirConfigurado();
        String estado = aleatorio(24);
        String verificador = aleatorio(48);
        pendentes.put(eu(), new Pendente(estado, verificador, Instant.now(relogio)));
        return new InicioConexao(google.urlDeAutorizacao(estado, desafio(verificador)));
    }

    public EstadoGoogle concluir(ConclusaoConexao dados) {
        exigirConfigurado();
        Long pessoaId = eu();
        Codigo codigo = lerCodigo(dados == null ? null : dados.endereco());
        Pendente pendente = pendentes.remove(pessoaId);
        if (pendente == null || pendente.criadoEm().plus(VALIDADE_DO_PEDIDO).isBefore(Instant.now(relogio)))
            throw new RegraDeNegocioException("O pedido expirou. Clique em \"Conectar Google\" de novo.");
        if (codigo.estado() != null && !codigo.estado().equals(pendente.estado()))
            throw new RegraDeNegocioException("Esse endereço é de outro pedido. Clique em \"Conectar Google\" de novo.");
        Token token;
        try {
            token = google.trocarCodigo(codigo.codigo(), pendente.verificador());
        } catch (GoogleApi.AcessoNegado e) {
            throw new RegraDeNegocioException("O Google não aceitou o código. Clique em \"Conectar Google\" de novo.");
        }
        if (token.refreshToken() == null)
            throw new RegraDeNegocioException("O Google não mandou o acesso permanente. Tire o acesso do app em "
                    + "myaccount.google.com/permissions e conecte de novo.");
        String email = google.calendarios(token.accessToken()).stream().filter(c -> Boolean.TRUE.equals(c.primary()))
                .map(Calendario::id).findFirst().orElse(null);
        tx.executeWithoutResult(s -> {
            String agendaCasa = contas.findById(pessoaId).map(ContaGoogle::getCalendarioCasaId).orElse(null);
            ContaGoogle conta = new ContaGoogle(pessoaId, cofre.cifrar(token.refreshToken()), email, Instant.now(relogio));
            conta.usarCalendarioCasa(agendaCasa);
            contas.save(conta);
        });
        sincronizacao.sincronizarEmSegundoPlano(pessoaId);
        return estado();
    }

    public void sincronizar() {
        Long pessoaId = eu();
        if (!contas.existsById(pessoaId)) throw new RegraDeNegocioException("Conecte o Google antes");
        sincronizacao.sincronizarEmSegundoPlano(pessoaId);
    }

    public void desconectar() {
        Long pessoaId = eu();
        sincronizacao.semSincronizarAoMesmoTempo(() -> contas.findById(pessoaId).ifPresent(conta -> {
            try {
                String refresh = cofre.decifrar(conta.getRefreshTokenCifrado());
                if (conta.getCalendarioCasaId() != null) google.excluirCalendario(google.acesso(refresh), conta.getCalendarioCasaId());
                google.revogar(refresh);
            } catch (RestClientException | GoogleApi.AcessoNegado | IllegalStateException e) {
                log.warn("Agenda: não consegui limpar o Google ao desconectar ({})", e.getClass().getSimpleName());
            }
            tx.executeWithoutResult(s -> {
                eventos.apagarDaPessoa(pessoaId);
                enviados.apagarDaPessoa(pessoaId);
                contas.deleteById(pessoaId);
            });
        }));
    }

    static Codigo lerCodigo(String texto) {
        if (texto == null || texto.isBlank()) throw new RegraDeNegocioException("Cole o endereço da página que abriu depois de autorizar");
        String t = texto.strip();
        if (t.contains("error=")) throw new RegraDeNegocioException("O acesso não foi autorizado no Google");
        if (t.contains("code=")) {
            var parametros = UriComponentsBuilder.fromUriString(t).build().getQueryParams();
            String codigo = parametros.getFirst("code");
            if (codigo == null || codigo.isBlank()) throw new RegraDeNegocioException("Não achei o código no endereço colado");
            String estado = parametros.getFirst("state");
            return new Codigo(decodificar(codigo), estado == null ? null : decodificar(estado));
        }
        if (t.matches("[A-Za-z0-9/_.\\-]{10,}")) return new Codigo(t, null);
        throw new RegraDeNegocioException("Não reconheci o endereço. Copie o endereço inteiro da página do 127.0.0.1");
    }

    private static String decodificar(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    private void exigirConfigurado() {
        if (!props.configurado()) throw new RegraDeNegocioException("O Google Agenda não está configurado no servidor");
    }

    private Long eu() {
        return usuarioLogado.atual().getPessoaId();
    }

    private String aleatorio(int bytes) {
        byte[] b = new byte[bytes];
        aleatorio.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String desafio(String verificador) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(verificador.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

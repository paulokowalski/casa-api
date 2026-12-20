package com.kowalski.casaapi.crescimento.foto;

import com.kowalski.casaapi.crescimento.comum.ArmazenamentoIndisponivelException;
import com.kowalski.casaapi.crescimento.comum.NaoAutenticadoException;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento", produces = MediaType.APPLICATION_JSON_VALUE)
public class FotoController implements FotoControllerDoc {
    public static final String CAMINHO_ARQUIVO = "/v1/crescimento/fotos/{id}/arquivo";
    public static final String CAMINHO_SESSAO = "/v1/crescimento/fotos/sessao";
    private static final String BEARER = "Bearer ";
    private static final String PEDE_LOGIN = "Entre no sistema para ver as fotos";
    private static final Duration CACHE = Duration.ofDays(365);

    private final FotoService service;
    private final Clock relogio;

    @Override
    @PostMapping(path = "/criancas/{criancaId}/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public FotoResponse enviar(@PathVariable UUID criancaId, @RequestParam("arquivo") MultipartFile arquivo) throws IOException {
        return service.enviar(criancaId, arquivo.getBytes());
    }

    @Override
    @GetMapping("/criancas/{criancaId}/fotos")
    public List<FotoResponse> listar(@PathVariable UUID criancaId) {
        return service.listar(criancaId);
    }

    @Override
    @GetMapping("/fotos/{id}")
    public FotoResponse buscar(@PathVariable UUID id) {
        return service.buscar(id);
    }

    @Override
    @DeleteMapping("/fotos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }

    @Override
    @PostMapping("/fotos/sessao")
    public ResponseEntity<Void> abrirSessao(@RequestHeader(HttpHeaders.AUTHORIZATION) String autorizacao, HttpServletRequest requisicao) {
        if (!autorizacao.startsWith(BEARER)) throw new NaoAutenticadoException(PEDE_LOGIN);
        String token = autorizacao.substring(BEARER.length());
        Duration validade = Duration.between(relogio.instant(), vencimento(token));
        var cookie = CookieDasFotos.abrir(token, validade, requisicao.getContextPath(), requisicao.isSecure());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }

    private static Instant vencimento(String token) {
        try {
            return Objects.requireNonNull(SignedJWT.parse(token).getJWTClaimsSet().getExpirationTime()).toInstant();
        } catch (ParseException | NullPointerException _) {
            throw new NaoAutenticadoException(PEDE_LOGIN);
        }
    }

    @Override
    @DeleteMapping("/fotos/sessao")
    public ResponseEntity<Void> fecharSessao(HttpServletRequest requisicao) {
        var cookie = CookieDasFotos.fechar(requisicao.getContextPath(), requisicao.isSecure());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header("Clear-Site-Data", "\"cache\"")
                .build();
    }

    @Override
    @GetMapping(path = "/fotos/{id}/arquivo", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<Resource> arquivo(@PathVariable UUID id, @RequestParam("v") Variante v) {
        Resource r;
        try {
            r = service.arquivo(id, v);
        } catch (SemPermissaoException _) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (NaoEncontradoException _) {
            return ResponseEntity.notFound().build();
        } catch (ArmazenamentoIndisponivelException e) {
            log.error("{}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(CACHE).cachePrivate().immutable())
                .header("Content-Disposition", "inline; filename=\"foto-" + id + "-" + v.name().toLowerCase() + ".jpg\"")
                .body(r);
    }
}

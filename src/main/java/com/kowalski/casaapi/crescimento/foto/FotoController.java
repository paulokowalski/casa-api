package com.kowalski.casaapi.crescimento.foto;

import com.kowalski.casaapi.crescimento.comum.ArmazenamentoIndisponivelException;
import com.kowalski.casaapi.crescimento.comum.NaoAutenticadoException;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.SemPermissaoException;
import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import com.nimbusds.jwt.SignedJWT;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Crescimento: fotos", description = "Fotos das crianças, guardadas em disco e servidas só para quem está logado")
public class FotoController {
    public static final String CAMINHO_ARQUIVO = "/v1/crescimento/fotos/{id}/arquivo";
    public static final String CAMINHO_SESSAO = "/v1/crescimento/fotos/sessao";
    private static final String BEARER = "Bearer ";
    private static final String PEDE_LOGIN = "Entre no sistema para ver as fotos";
    private static final Duration CACHE = Duration.ofDays(365);

    private final FotoService service;
    private final Clock relogio;

    @PostMapping(path = "/criancas/{criancaId}/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enviar foto", description = "JPG ou PNG até 25 MB, no campo 'arquivo'. A foto é endireitada, perde os "
            + "metadados (inclusive GPS) e é gravada em 3 tamanhos. A mesma foto enviada de novo não é duplicada (jaExistia=true). Só responsáveis.")
    public FotoResponse enviar(@PathVariable UUID criancaId, @RequestParam("arquivo") MultipartFile arquivo) throws IOException {
        return service.enviar(criancaId, arquivo.getBytes());
    }

    @GetMapping("/criancas/{criancaId}/fotos")
    @Operation(summary = "Fotos da criança", description = "Mais recentes primeiro, com o endereço fixo de cada tamanho.")
    public List<FotoResponse> listar(@PathVariable UUID criancaId) {
        return service.listar(criancaId);
    }

    @GetMapping("/fotos/{id}")
    @Operation(summary = "Dados da foto", description = "Com o endereço fixo de cada tamanho (abre com o cookie das fotos ou com o login).")
    public FotoResponse buscar(@PathVariable UUID id) {
        return service.buscar(id);
    }

    @DeleteMapping("/fotos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir foto", description = "Apaga também os arquivos. Só responsáveis.")
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }

    @PostMapping("/fotos/sessao")
    @Operation(summary = "Abrir as fotos neste navegador", description = "Grava o cookie HttpOnly que deixa as tags <img> "
            + "abrirem as fotos com o login atual. Vale só para as rotas das fotos e até o login vencer.")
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

    @DeleteMapping("/fotos/sessao")
    @Operation(summary = "Fechar as fotos neste navegador", description = "Apaga o cookie das fotos e o cache "
            + "deste site no navegador (ao sair do sistema), para as fotos não ficarem guardadas no aparelho.")
    public ResponseEntity<Void> fecharSessao(HttpServletRequest requisicao) {
        var cookie = CookieDasFotos.fechar(requisicao.getContextPath(), requisicao.isSecure());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header("Clear-Site-Data", "\"cache\"")
                .build();
    }

    @GetMapping(path = "/fotos/{id}/arquivo", produces = MediaType.IMAGE_JPEG_VALUE)
    @Operation(summary = "Imagem", description = "Exige o login, pelo cookie das fotos (POST /fotos/sessao) ou pelo cabeçalho, "
            + "e ser da família da criança. O arquivo nunca muda: fica no cache do navegador por um ano.")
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

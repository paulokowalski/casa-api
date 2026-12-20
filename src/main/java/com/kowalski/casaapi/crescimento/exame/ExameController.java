package com.kowalski.casaapi.crescimento.exame;

import com.kowalski.casaapi.crescimento.exame.ExameDtos.ArquivoExame;
import com.kowalski.casaapi.crescimento.exame.ExameDtos.ExameInput;
import com.kowalski.casaapi.crescimento.exame.ExameDtos.ExameResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}/exames", produces = MediaType.APPLICATION_JSON_VALUE)
public class ExameController implements ExameControllerDoc {

    private final ExameService service;

    @Override
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ExameResponse enviar(@PathVariable UUID criancaId, @RequestParam("arquivo") MultipartFile arquivo,
                                @ModelAttribute ExameInput exame) throws IOException {
        byte[] dados = arquivo.getBytes();
        try {
            return service.enviar(criancaId, dados, arquivo.getOriginalFilename(), exame);
        } catch (DataIntegrityViolationException e) {
            return service.jaEnviado(criancaId, dados).orElseThrow(() -> e);
        }
    }

    @Override
    @GetMapping
    public List<ExameResponse> listar(@PathVariable UUID criancaId) {
        return service.listar(criancaId);
    }

    @Override
    @PutMapping("/{id}")
    public ExameResponse atualizar(@PathVariable UUID criancaId, @PathVariable UUID id, @RequestBody ExameInput dados) {
        return service.atualizar(criancaId, id, dados);
    }

    @Override
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID criancaId, @PathVariable UUID id) {
        service.excluir(criancaId, id);
    }

    @Override
    @GetMapping(path = "/{id}/arquivo", produces = {MediaType.APPLICATION_PDF_VALUE, MediaType.IMAGE_JPEG_VALUE})
    public ResponseEntity<Resource> arquivo(@PathVariable UUID criancaId, @PathVariable UUID id) {
        ArquivoExame a = service.arquivo(criancaId, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.tipo().contentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Robots-Tag", "noindex, nofollow, noarchive, noai, noimageai")
                .header("Content-Disposition", ContentDisposition.inline().filename(a.nomeArquivo(), StandardCharsets.UTF_8).build().toString())
                .body(a.conteudo());
    }
}

package com.kowalski.casaapi.crescimento.album;

import com.kowalski.casaapi.crescimento.album.AlbumDtos.AlbumInput;
import com.kowalski.casaapi.crescimento.album.AlbumDtos.AlbumResponse;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/v1/crescimento/criancas/{criancaId}/album", produces = MediaType.APPLICATION_JSON_VALUE)
public class AlbumController implements AlbumControllerDoc {

    private final AlbumService service;

    @Override
    @GetMapping
    public AlbumResponse album(@PathVariable UUID criancaId) {
        return service.album(criancaId);
    }

    @Override
    @PutMapping("/{chave}")
    public RegistroResponse salvar(@PathVariable UUID criancaId, @PathVariable String chave, @RequestBody AlbumInput dados) {
        return service.salvar(criancaId, chave, dados);
    }

    @Override
    @PostMapping("/especiais")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistroResponse novoEspecial(@PathVariable UUID criancaId, @RequestBody AlbumInput dados) {
        return service.novoEspecial(criancaId, dados);
    }

    @Override
    @DeleteMapping("/{chave}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID criancaId, @PathVariable String chave) {
        service.excluir(criancaId, chave);
    }
}

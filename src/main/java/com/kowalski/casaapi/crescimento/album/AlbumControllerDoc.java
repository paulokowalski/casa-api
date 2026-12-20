package com.kowalski.casaapi.crescimento.album;

import com.kowalski.casaapi.crescimento.album.AlbumDtos.AlbumInput;
import com.kowalski.casaapi.crescimento.album.AlbumDtos.AlbumResponse;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;

@Tag(name = "Crescimento: álbum", description = "Mêsversários, primeiras vezes e momentos especiais")
interface AlbumControllerDoc {

    @Operation(summary = "Álbum", description = "Lugares do álbum com a capa, a situação (FEITO, HOJE, PENDENTE, FUTURO) e o aviso do mêsversário.")
    AlbumResponse album(UUID criancaId);

    @Operation(summary = "Guardar fotos num lugar do álbum", description = "Cria ou altera o registro do lugar (ex.: nascimento, mes-3, ano-1, "
            + "primeira-sorriso). O registro aparece também na linha do tempo. Só responsáveis.")
    RegistroResponse salvar(UUID criancaId, String chave, @Valid AlbumInput dados);

    @Operation(summary = "Novo momento especial", description = "Com o nome em albumTitulo (batizado, primeira praia...). Só responsáveis.")
    RegistroResponse novoEspecial(UUID criancaId, @Valid AlbumInput dados);

    @Operation(summary = "Tirar do álbum", description = "Apaga o registro do lugar com as fotos. Só responsáveis.")
    void excluir(UUID criancaId, String chave);
}

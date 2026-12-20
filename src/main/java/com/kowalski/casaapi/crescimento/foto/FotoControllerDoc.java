package com.kowalski.casaapi.crescimento.foto;

import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Tag(name = "Crescimento: fotos", description = "Fotos das crianças, guardadas em disco e servidas só para quem está logado")
interface FotoControllerDoc {

    @Operation(summary = "Enviar foto", description = "JPG ou PNG até 25 MB, no campo 'arquivo'. A foto é endireitada, perde os "
            + "metadados (inclusive GPS) e é gravada em 3 tamanhos. A mesma foto enviada de novo não é duplicada (jaExistia=true). Só responsáveis.")
    FotoResponse enviar(UUID criancaId, MultipartFile arquivo) throws IOException;

    @Operation(summary = "Fotos da criança", description = "Mais recentes primeiro, com o endereço fixo de cada tamanho.")
    List<FotoResponse> listar(UUID criancaId);

    @Operation(summary = "Dados da foto", description = "Com o endereço fixo de cada tamanho (abre com o cookie das fotos ou com o login).")
    FotoResponse buscar(UUID id);

    @Operation(summary = "Excluir foto", description = "Apaga também os arquivos. Só responsáveis.")
    void excluir(UUID id);

    @Operation(summary = "Abrir as fotos neste navegador", description = "Grava o cookie HttpOnly que deixa as tags <img> "
            + "abrirem as fotos com o login atual. Vale só para as rotas das fotos e até o login vencer.")
    ResponseEntity<Void> abrirSessao(String autorizacao, HttpServletRequest requisicao);

    @Operation(summary = "Fechar as fotos neste navegador", description = "Apaga o cookie das fotos e o cache "
            + "deste site no navegador (ao sair do sistema), para as fotos não ficarem guardadas no aparelho.")
    ResponseEntity<Void> fecharSessao(HttpServletRequest requisicao);

    @Operation(summary = "Imagem", description = "Exige o login, pelo cookie das fotos (POST /fotos/sessao) ou pelo cabeçalho, "
            + "e ser da família da criança. O arquivo nunca muda: fica no cache do navegador por um ano.")
    ResponseEntity<Resource> arquivo(UUID id, Variante v);
}
